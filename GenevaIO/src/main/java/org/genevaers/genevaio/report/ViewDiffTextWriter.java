package org.genevaers.genevaio.report;

/*
 * Copyright Contributors to the GenevaERS Project. SPDX-License-Identifier: Apache-2.0 (c) Copyright IBM Corporation 2008.
 * 
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *   http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

import java.io.IOException;
import java.io.Writer;
import java.util.Iterator;

import org.genevaers.genevaio.fieldnodes.ComparisonState;
import org.genevaers.genevaio.fieldnodes.ContextNode;
import org.genevaers.genevaio.fieldnodes.FieldNodeBase;
import org.genevaers.genevaio.fieldnodes.NumericFieldNode;
import org.genevaers.genevaio.fieldnodes.StringFieldNode;
import org.genevaers.repository.Repository;
import org.genevaers.repository.components.UserExit;

/**
 * Writes the View differences found when comparing two VDPs.
 * The functions rely on the field writing helpers of the supplied VDPTextWriter.
 */
public class ViewDiffTextWriter {

	private ViewDiffTextWriter() {
	}

	static void writeViewPropertyDiffs(VDPTextWriter w, FieldNodeBase view, Writer fw) throws IOException {
		boolean compareMode = w.compareMode;
		w.writeFieldNameValuePairWithOveride(view.getChildrenByName("View ID"), VDPTextWriter.INDENT,"View ID", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(view.getChildrenByName("Name"), VDPTextWriter.INDENT,"Name", fw, compareMode);
		String vtype = ((StringFieldNode)view.getChildrenByName("ViewType")).getValue();
		w.writeFieldNameValuePairWithOveride(view.getChildrenByName("ViewType"), VDPTextWriter.INDENT,"View Phase", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(view.getChildrenByName("OutputPageSizeMax"), VDPTextWriter.INDENT,"Lines Per Page", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(view.getChildrenByName("OutputLineSizeMax"), VDPTextWriter.INDENT,"Report Width", fw, compareMode);
		//Need some juggling here in case there is a diff
		NumericFieldNode crnum = (NumericFieldNode)view.getChildrenByName("ControlRecordId");
		String crName = Repository.getControlRecords().get(crnum.getValue()).getName();
		if(compareMode) {
			if(crnum.getState() == ComparisonState.DIFF){
				String crNameDiff = Repository.getControlRecords().get(crnum.getDiffValue()).getName();
				w.writeManualFieldDiff(VDPTextWriter.INDENT, "Control Record", crName, crNameDiff, fw);
			}
		} else {
			w.writeManualField(VDPTextWriter.INDENT, "Control Record", crName, fw, compareMode);
		}
		
		//There is always an extract phase - there may be a format phase too
		ContextNode ext = (ContextNode) view.getChildrenByName("Extract Phase");
		// if(ext.getState() == ComparisonState.DIFF) {
			writeExtractPhaseDiffs(w, view, fw, compareMode);
		// }
		// ContextNode fmtp = (ContextNode) view.getChildrenByName("Format Phase");
		// if(fmtp.getState() == ComparisonState.DIFF) {
			if(vtype.equalsIgnoreCase("Summary") || vtype.equalsIgnoreCase("Detail")) {
				writeFormatPhaseDiffs(w, view, fw, compareMode);
			}
		// }
		ContextNode vss = (ContextNode) view.getChildrenByName("Sources");
		if(vss.getState() == ComparisonState.DIFF) {
			w.writeViewSources(view, fw, compareMode);
		}
		writeViewColumnDiffs(w, view, fw, compareMode);
	}

	static void writeExtractPhaseDiffs(VDPTextWriter w, FieldNodeBase view, Writer fw, boolean compareMode) throws IOException {
		//For diff tree to work we need to add the context node with the diff state
		//So this needs to be done at reader stage when building the tree
		//This means the manual stuff will disappear?
		//getNodes and precheck state
		boolean diff = false;
		StringFieldNode aggf = (StringFieldNode)view.getChildrenByName("ExtractSummarized");
		diff = diff || aggf.isNotInstance(); 
		FieldNodeBase efn = view.getChildrenByName("ExtractFileNumber");
		diff= diff || efn.isNotInstance();
		NumericFieldNode maxr = (NumericFieldNode)view.getChildrenByName("MaxExtractSummaryRecords");
		diff = diff || maxr.isNotInstance();
		NumericFieldNode recs = (NumericFieldNode)view.getChildrenByName("ExtractMaxRecCount");
		diff = diff || recs.isNotInstance();
		NumericFieldNode wein = (NumericFieldNode) view.getChildrenByName("WriteExitId");
		diff = diff || wein.isNotInstance();
		StringFieldNode wepn = (StringFieldNode) view.getChildrenByName("WriteExitParams");
		diff = diff || wepn.isNotInstance();
		//Format of this should change to follow the workbench
		//Record Aggregation section
		//Output Record Limit section
		if(diff) {
			w.writeSubheading("Extract Phase", fw);
			String agg = aggf.getValue();
			if(aggf.isNotInstance()) {
				w.writeManualFieldDiff(VDPTextWriter.DINDENT, "Record Aggregation", aggf.getDiffValue().equalsIgnoreCase("True") ? "1" : "0", aggf.getValue().equalsIgnoreCase("True") ? "1" : "0",fw);
			}

			w.writeFieldNameValuePairWithOveride(efn, VDPTextWriter.DINDENT,"File Number", fw, compareMode);
			w.writeFieldNameValuePairWithOveride(maxr, VDPTextWriter.DINDENT,"Buffer Size", fw, compareMode);
			w.writeFieldNameValuePairWithOveride(recs, VDPTextWriter.DINDENT,"Output Limit", fw, compareMode);
			if(wein != null && wein.isNotInstance()) {
				UserExit newex = Repository.getUserExits().get(wein.getValue());
				UserExit oldex = Repository.getUserExits().get(wein.getDiffValue());
				String newexName = newex != null ? newex.getName() : "";
				String oldexName = oldex != null ? oldex.getName() : "";
				w.writeManualFieldDiff(VDPTextWriter.DINDENT, "User Exit Name", oldexName, newexName, fw);
			}
			w.writeFieldNameValuePairWithOveride(wepn, VDPTextWriter.DINDENT,"User Exit Parameters", fw, compareMode);
		}
	}

	static void writeFormatPhaseDiffs(VDPTextWriter w, FieldNodeBase view, Writer fw, boolean compareMode) throws IOException {
		boolean diff = false;
		ContextNode outfc = (ContextNode) view.getChildrenByName("Output");		
		FieldNodeBase outf = outfc.getChildren().get(0);
		diff = diff || outfc.isNotInstance();
		NumericFieldNode fein = (NumericFieldNode) view.getChildrenByName("FormatExitId");
		diff = diff || fein.isNotInstance();
		StringFieldNode fepn = (StringFieldNode) view.getChildrenByName("FormatExitParams");
		diff = diff || fepn.isNotInstance();
		if(diff) {
			w.writeSubheading("Format Phase", fw);
			//writeContext(ext, fw);
			
			w.writeFieldNameValuePairWithOveride(outf.getChildrenByName("LogicalFilename"), VDPTextWriter.DINDENT,"Output Logical File", fw, compareMode);
			w.writeFieldNameValuePairWithOveride(outf.getChildrenByName("Name"), VDPTextWriter.DINDENT,"Output Physical File", fw, compareMode);
			if(fein != null && fein.isNotInstance()) {
				UserExit newex = Repository.getUserExits().get(fein.getValue());
				UserExit oldex = Repository.getUserExits().get(fein.getDiffValue());
				String newexName = newex != null ? newex.getName() : "";
				String oldexName = oldex != null ? oldex.getName() : "";
				w.writeManualFieldDiff(VDPTextWriter.DINDENT, "User Exit Name", oldexName, newexName, fw);
			}
		}
		w.writeFieldNameValuePairWithOveride(fepn, VDPTextWriter.DINDENT,"User Exit Parameters", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(view.getChildrenByName("ExtractMaxRecCount"), VDPTextWriter.DINDENT,"Output Limit", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(outf.getChildrenByName("FieldDelimiter"), VDPTextWriter.DINDENT,"Field Delimiter", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(outf.getChildrenByName("TextDelimiter"), VDPTextWriter.DINDENT,"String Delimiter", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(view.getChildrenByName("GenerateDelimitedHeader"), VDPTextWriter.DINDENT,"Include a header row", fw, compareMode);
		StringFieldNode ffn = (StringFieldNode) view.getChildrenByName("FormatFilter");
		if(ffn != null) {
			w.writeFieldNameValuePairWithOveride(view.getChildrenByName("FormatFilter"), VDPTextWriter.DINDENT,"Record Filter", fw, compareMode);
		}
	}

	private static boolean precheckFormatDiffs() {
		return true;
	}

	static void writeViewColumnDiffs(VDPTextWriter w, FieldNodeBase view, Writer fw, boolean compareMode) throws IOException {
		w.writeSubheading("Column Properties", fw);
		ContextNode vcs = (ContextNode) view.getChildrenByName("Columns");
		Iterator<FieldNodeBase> vci = vcs.getChildren().iterator();
		while (vci.hasNext()) {
			FieldNodeBase vc = vci.next();
			if(vc.getState() == ComparisonState.DIFF) {
				w.writeSubheading(VDPTextWriter.INDENT + "Column Data", fw);
				writeViewColumnDetailDiffs(w, vc, fw, compareMode);
			}
		}
	}

	static void writeViewColumnDetailDiffs(VDPTextWriter w, FieldNodeBase vc, Writer fw, boolean compareMode) throws IOException {
		w.writeManualField(VDPTextWriter.DDINDENT, "Name", ((StringFieldNode)vc.getChildrenByName("Name")).getValue(), fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("OrdinalPosition"), VDPTextWriter.DDINDENT,"Ordinal Position", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("HeaderLine1"), VDPTextWriter.DDINDENT,"Heading 1", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("HeaderLine2"), VDPTextWriter.DDINDENT,"Heading 2", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("HeaderLine3"), VDPTextWriter.DDINDENT,"Heading 3", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("StartPosition"), VDPTextWriter.DDINDENT,"Start Position", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("DataType"), VDPTextWriter.DDINDENT,"Data Type", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("DateCode"), VDPTextWriter.DDINDENT,"Date/Time Format", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("FieldLength"), VDPTextWriter.DDINDENT,"Length", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("JustifyId"), VDPTextWriter.DDINDENT,"Data Alignment", fw, compareMode);
		
		StringFieldNode hidden = ((StringFieldNode)vc.getChildrenByName("Hidden"));
		if(hidden.getState() == ComparisonState.DIFF) {
			w.writeManualFieldDiff(VDPTextWriter.DDINDENT, "Visible", hidden.getValue().equals("1") ? "False" : "True", hidden.getDiffValue().equals("1") ? "False" : "True", fw);
		}
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("SpacesBeforeColumn"), VDPTextWriter.DDINDENT,"Spaces before column", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("HeaderJustifyId"), VDPTextWriter.DDINDENT,"Header Alignment", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("DecimalCount"), VDPTextWriter.DDINDENT,"Decimal Places", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("Rounding"), VDPTextWriter.DDINDENT,"Scaling Factor", fw, compareMode);
		w.writeFieldNameValuePairWithOveride(vc.getChildrenByName("Signed"), VDPTextWriter.DDINDENT,"Signed Flag", fw, compareMode);
		StringFieldNode rm = (StringFieldNode) vc.getChildrenByName("ReportMask");
		if(rm.getState() == ComparisonState.DIFF) {
			String rmv = w.sillyFormatCodeMap.get(rm.getValue());
			String rmdv = w.sillyFormatCodeMap.get(rm.getDiffValue());		
			w.writeManualFieldDiff(VDPTextWriter.DDINDENT, "Numeric Mask", rmv, rmdv, fw);
		}
		StringFieldNode calc = (StringFieldNode) vc.getChildrenByName("Calculation");
		if(calc != null) {
			w.writeFieldNameValuePairWithOveride(calc, VDPTextWriter.DDINDENT,"Format Phase Column Logic", fw, compareMode);
		}
		StringFieldNode stt = (StringFieldNode)(vc.getChildrenByName("SubtotalType"));
		if(stt.getState() == ComparisonState.DIFF) {
			String sttNew = stt.getValue();
			String sttOLD = stt.getDiffValue();
			w.writeManualFieldDiff(VDPTextWriter.DDINDENT, "SubtotalType", sttOLD, sttNew, fw);
		}
		//w.writeFieldNameValuePairWithOveride(, VDPTextWriter.DDINDENT,"Record Aggregation Function", fw, compareMode);
		String extractArea = ((StringFieldNode)vc.getChildrenByName("ExtractArea")).getValue();
		if(extractArea.equalsIgnoreCase("Sortkey")) {
			ContextNode sk = (ContextNode) vc.getChildrenByName("SortKey");
			w.writeSortKey(sk, fw, compareMode);
		}
		ContextNode vccsn = (ContextNode) vc.getChildrenByName("ColumnSources");
		if(vccsn.getState() != ComparisonState.INSTANCE) {
			writeViewColumnSourcesDiffs(w, vccsn, fw, compareMode);
		}

	}

// 	private static subtotal(StringFieldNode val) {
//     INVALID("INVALID", "INVALID"), 
//     NONE("NONE", "NONE"), 
//     SUM("SUM", "SUM"), 
//     MAX("MAX", "MAX"), 
//     MIN("MIN", "MIN"), 
//     FIRST("FIRST", "FIRST"), 
//     LAST("LAST", "LAST"), 
//     DETAILCALC("DETAILCALC", "DCALC"), 
//     BREAKCALC("BREAKCALC", "BCALC"), 
//     SUMMARYRECALC("SUMMARYRECALC", "RCALC"), 
//     DETAILMAX("DETAILMAX", "DMAX"), 
//     DETAILMIN("DETAILMIN", "DMIN"), 
//     DETAILFIRST("DETAILFIRST", "DFRST"), 
//     DETAILLAST("DETAILLAST", "DLAST"); 
//     switch(val.getValue())
//     {
//     case     "INVALID":
//         addField(CFG_VIEW_GRP_AGG_FUNC, "None");
//         break;
//     case     "SUM":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Sum");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "Sum");
//         break;
//     case     "MAX":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Sum");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "Maximum");
//         break;
//     case     "MIN":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Sum");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "Minimum");
//         break;
//     case     "FIRST":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Sum");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "First");
//         break;
//     case     "LAST":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Sum");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "Last");
//         break;
//     case     "DETAILCALC":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Detail Calculation");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "None");
//         break;
//     case     "BREAKCALC":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Group Calculation");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "None");
//         break;
//     case     "SUMMARYRECALC":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Summary Recalculation");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "None");
//         break;
//     case     "DETAILMAX":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Maximum");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "None");
//         break;
//     case     "DETAILMIN":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Minimum");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "None");
//         break;
//     case     "DETAILFIRST":
//         addField(CFG_VIEW_REC_AGG_FUNC, "First");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "None");
//         break;
//     case     "DETAILLAST":
//         addField(CFG_VIEW_REC_AGG_FUNC, "Last");
//         addField(CFG_VIEW_GRP_AGG_FUNC, "None");
//         break;
//     }
// }
	static void writeViewColumnSourcesDiffs(VDPTextWriter w, ContextNode vccsn, Writer fw, boolean compareMode) throws IOException {
		w.writeSubheading(VDPTextWriter.DINDENT + "Column Sources", fw);
		Iterator<FieldNodeBase> vcsi = vccsn.getChildren().iterator();
		while (vcsi.hasNext()) {
			FieldNodeBase vcs = vcsi.next();
			//switch on source type and vary what is printed
			StringFieldNode srcTypeNode = (StringFieldNode)vcs.getChildrenByName("SourceType");
			if(srcTypeNode.getState() == ComparisonState.DIFF) {
				w.writeManualField(VDPTextWriter.DDDINDENT, "VDPOLD: Column Source Field", srcTypeNode.getDiffValue(), fw, false);
				writeOldViewColumnSource(w, vcs, fw, srcTypeNode.getDiffValue());
				w.writeManualField(VDPTextWriter.DDDINDENT, "VDPNEW: Column Source Field", srcTypeNode.getValue(), fw, false);
				writeNewViewColumnSource(w, vcs, fw, srcTypeNode.getValue());
			}
			if(srcTypeNode.getValue().equals("LOGICTEXT") || srcTypeNode.getValue().equals("FRMLA")) {
				StringFieldNode logic = (StringFieldNode) vcs.getChildrenByName("LogicText");
				if(logic.isNotInstance()) {
					w.writeFieldNameValuePairWithOveride(vcs.getChildrenByName("LogicText"), VDPTextWriter.DDDINDENT,"Logic Text", fw, true);
				}
			}
		}
	}

	private static void writeOldViewColumnSource(VDPTextWriter w, FieldNodeBase vcs, Writer fw, String srcType) throws IOException {
		
			//switch on source type and vary what is printed
			switch(srcType) {
				case "CONSTANT":
					w.writeFieldNameValuePairWithOveride(vcs.getChildrenByName("SrcValue"), VDPTextWriter.DDDINDENT,"Value", fw, true);
					break;
				case "EVENTLR": {
					int lrfid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrFieldId")).getDiffValue();
					String fieldName = Repository.getFields().get(lrfid).getName();
					w.writeManualField(VDPTextWriter.DDDINDENT, "Column Source Field", fieldName, fw, true);
				}
				break;
				case "FRMLA":
				case "LOGICTEXT":
					StringFieldNode logic = (StringFieldNode) vcs.getChildrenByName("LogicText");
					w.writeManualField(VDPTextWriter.DDDINDENT, "Logic Text", logic.getValue(), fw, true);
					break;
				case "LOOKUP": {
					int joinid = ((NumericFieldNode)vcs.getChildrenByName("SrcJoinId")).getDiffValue();
					int lrid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrId")).getDiffValue();
					int lrfid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrFieldId")).getDiffValue();
					String jn = Repository.getLookups().get(joinid).getName();
					w.writeManualField(VDPTextWriter.DDDINDENT, "Lookup Path", jn, fw, true);
					String fieldName = Repository.getFields().get(lrfid).getName();
					w.writeManualField(VDPTextWriter.DDDINDENT, "Lookup Field", fieldName, fw, true);
				}
					break;
			}
	}

	private static void writeNewViewColumnSource(VDPTextWriter w, FieldNodeBase vcs, Writer fw, String srcType) throws IOException {
		
			//switch on source type and vary what is printed
			switch(srcType) {
				case "CONSTANT":
					w.writeFieldNameValuePairWithOveride(vcs.getChildrenByName("SrcValue"), VDPTextWriter.DDDINDENT,"Value", fw, true);
					break;
				case "EVENTLR": {
					int lrfid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrFieldId")).getValue();
					String fieldName = Repository.getFields().get(lrfid).getName();
					w.writeManualField(VDPTextWriter.DDDINDENT, "Column Source Field", fieldName, fw, true);
				}
				break;
				case "FRMLA":
				case "LOGICTEXT":
					StringFieldNode logic = (StringFieldNode) vcs.getChildrenByName("LogicText");
					w.writeManualField(VDPTextWriter.DDDINDENT, "Logic Text", logic.getValue(), fw, true);
					break;
				case "LOOKUP": {
					int joinid = ((NumericFieldNode)vcs.getChildrenByName("SrcJoinId")).getValue();
					int lrid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrId")).getValue();
					int lrfid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrFieldId")).getValue();
					String jn = Repository.getLookups().get(joinid).getName();
					w.writeManualField(VDPTextWriter.DDDINDENT, "Lookup Path", jn, fw, true);
					String fieldName = Repository.getFields().get(lrfid).getName();
					w.writeManualField(VDPTextWriter.DDDINDENT, "Lookup Field", fieldName, fw, true);
				}
					break;
			}
	}

	private static void writeSrcType(VDPTextWriter w, Writer fw, boolean compareMode, FieldNodeBase vcs, String srcType) throws IOException {
		switch(srcType) {
			case "CONSTANT":
				w.writeManualField(VDPTextWriter.DDDINDENT, "Column Source Type", "Constant", fw, compareMode);
				w.writeFieldNameValuePairWithOveride(vcs.getChildrenByName("SrcValue"), VDPTextWriter.DDDINDENT,"Value", fw, compareMode);
				break;
			case "EVENTLR": {
				NumericFieldNode lrfidf = (NumericFieldNode)vcs.getChildrenByName("ViewSrcLrFieldId");
				int lrfidNew = lrfidf.getValue();
				int lrfidOld = lrfidf.getDiffValue();
				
				String newFiledName = Repository.getFields().get(lrfidNew).getName();
				String oldFiledName = Repository.getFields().get(lrfidOld).getName();
				w.writeManualFieldDiff(VDPTextWriter.DDDINDENT, "Column Source Field", oldFiledName, newFiledName, fw);
				}
				break;
			case "FRMLA":
			case "LOGICTEXT":
				StringFieldNode logic = (StringFieldNode) vcs.getChildrenByName("LogicText");
				if(logic.getState() == ComparisonState.DIFF) {
							String logicNew = "\n" + logic.getValue();
							String logicdOld = "\n" + logic.getDiffValue();
							w.writeManualFieldDiff(VDPTextWriter.DDDINDENT, "Logic Text", logicdOld, logicNew, fw);
				}
				// StringFieldNode logic = (StringFieldNode)vcs.getChildrenByName("LogicText");
				// String logicNew = logic.getValue();
				// String logicdOld = logic.getDiffValue();
				// w.writeManualFieldDiff(VDPTextWriter.DDDINDENT, "Logic Text", logicdOld, logicNew, fw);
				break;
			case "LOOKUP": {
				w.writeManualField(VDPTextWriter.DDDINDENT, "Column Source Type", "Lookup Field", fw, compareMode);
				NumericFieldNode joinid = (NumericFieldNode)vcs.getChildrenByName("SrcJoinId");
				NumericFieldNode lrn = (NumericFieldNode)vcs.getChildrenByName("ViewSrcLrId");
				NumericFieldNode fn = (NumericFieldNode)vcs.getChildrenByName("ViewSrcLrFieldId");
				if(joinid.getState() == ComparisonState.DIFF) {
					String newjname = Repository.getLookups().get(joinid.getValue()).getName();
					String oldjname = Repository.getLookups().get(joinid.getDiffValue()).getName();
					w.writeManualFieldDiff(VDPTextWriter.DDDINDENT, "Lookup Path", oldjname, newjname, fw);
				} else {
					String jname = Repository.getLookups().get(joinid.getValue()).getName();
					//just report lookup name
					w.writeManualField(VDPTextWriter.DDDINDENT, "Lookup Path", jname, fw, compareMode);
				}
				if(lrn.getState() == ComparisonState.DIFF) {
					//lookup join name in repo
				}
				if(fn.getState() == ComparisonState.DIFF) {
					String newFieldName = Repository.getFields().get(fn.getValue()).getName();
					String oldFieldName = Repository.getFields().get(fn.getDiffValue()).getName();
					w.writeManualFieldDiff(VDPTextWriter.DDDINDENT, "Lookup Field", oldFieldName, newFieldName, fw);
				} else {

				}
			}
				break;
		}
	}
}
