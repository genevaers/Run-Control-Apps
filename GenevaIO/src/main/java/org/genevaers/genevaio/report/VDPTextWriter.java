package org.genevaers.genevaio.report;

import java.io.File;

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
import java.nio.Buffer;
import java.text.Format;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import javax.xml.crypto.Data;
import javax.xml.transform.Source;

import org.apache.commons.lang3.StringUtils;
import org.genevaers.genevaio.fieldnodes.ComparisonState;
import org.genevaers.genevaio.fieldnodes.ContextNode;
import org.genevaers.genevaio.fieldnodes.FieldNodeBase;
import org.genevaers.genevaio.fieldnodes.MetadataNode;
import org.genevaers.genevaio.fieldnodes.NumericFieldNode;
import org.genevaers.genevaio.fieldnodes.RecordNode;
import org.genevaers.genevaio.fieldnodes.StringFieldNode;
import org.genevaers.genevaio.vdpfile.record.VDPRecord;
import org.genevaers.genevaio.fieldnodes.FieldNodeBase.FieldNodeType;
import org.genevaers.repository.Repository;
import org.genevaers.repository.components.LRField;
import org.genevaers.repository.components.LogicalFile;
import org.genevaers.repository.components.LogicalRecord;
import org.genevaers.repository.components.PhysicalFile;
import org.genevaers.repository.components.UserExit;

import com.fasterxml.jackson.annotation.JsonApplyView.NONE;
import com.google.common.flogger.FluentLogger;

import tools.jackson.databind.node.StringNode;

public class VDPTextWriter extends TextRecordWriter {
	static final String INDENT = "  ";
	static final String DINDENT = "    ";
	static final String DDINDENT = "      ";
	static final String DDDINDENT = "        ";

	private static final FluentLogger logger = FluentLogger.forEnclosingClass();
	
	private Map<Integer, ViewDetails> viewDetailsById = new TreeMap<>();
	private Map<Integer, LookupDetails> lookupDetailsById = new TreeMap<>();
	private Map<Integer, LrDetails> lrDetailsById = new TreeMap<>();
	private Set<Integer> ignoredLrs = new HashSet<>();

	private boolean cppCompare;
	boolean compareMode;

	Map<String, String> sillyFormatCodeMap = new HashMap<>();
	private LogicalRecord currentViewLR;
	private LogicalFile currentViewLF;

	public VDPTextWriter() {
		setIgnores();
    sillyFormatCodeMap.put("000000", "LN60N");
    sillyFormatCodeMap.put("#,##0", "LY10N");
    sillyFormatCodeMap.put("#,##0.0","LY11Y");
    sillyFormatCodeMap.put("#,##0.00","LY12Y");
    sillyFormatCodeMap.put("#,##0.000","LY13Y");
    sillyFormatCodeMap.put("#,##0.0000","LY14Y");
    sillyFormatCodeMap.put("#,##0.00000","LY15Y");
    sillyFormatCodeMap.put("#,##0.000000","LY16Y");
    sillyFormatCodeMap.put("#,##0.0000000","LY17Y");
    sillyFormatCodeMap.put("#,##0.00000000","LY18Y");
    sillyFormatCodeMap.put("(#,###.00)","PYN2Y");
    sillyFormatCodeMap.put("(#,#00.00)","PY22Y");
    sillyFormatCodeMap.put("#0.00","LN12Y");
    sillyFormatCodeMap.put("#0.000","LN13Y");
    sillyFormatCodeMap.put("#,###","LYN0N");
    sillyFormatCodeMap.put("(#,##0.00)","PY12Y");


    sillyFormatCodeMap.put("LNNAN", "No Mask");
    sillyFormatCodeMap.put("LNN0N", "-Z");
    sillyFormatCodeMap.put("LN10N", "-Z9");
    sillyFormatCodeMap.put("LN11Y", "-Z9.9");
    sillyFormatCodeMap.put("LN12Y", "-Z9.99");
    sillyFormatCodeMap.put("LN13Y", "-Z9.999");
    sillyFormatCodeMap.put("LN14Y", "-Z9.9999");
    sillyFormatCodeMap.put("LN15Y", "-Z9.99999");
    sillyFormatCodeMap.put("LN16Y", "-Z9.999999");
    sillyFormatCodeMap.put("LN17Y", "-Z9.9999999");
    sillyFormatCodeMap.put("LN18Y", "-Z9.99999999");
    sillyFormatCodeMap.put("LN20N", "-Z99");
    sillyFormatCodeMap.put("LN30N", "-Z999");
    sillyFormatCodeMap.put("LN40N", "-Z9999");
    sillyFormatCodeMap.put("LN50N", "-Z99999");
    sillyFormatCodeMap.put("LN60N", "-Z999999");
    sillyFormatCodeMap.put("LN70N", "-Z9999999");
    sillyFormatCodeMap.put("LN80N", "-Z99999999");
    sillyFormatCodeMap.put("LYN0N", "-Z,ZZZ");
    sillyFormatCodeMap.put("LY10N", "-Z,ZZ9");
    sillyFormatCodeMap.put("LY11Y", "-Z,ZZ9.9");
    sillyFormatCodeMap.put("LY12Y", "-Z,ZZ9.99");
    sillyFormatCodeMap.put("LY13Y", "-Z,ZZ9.999");
    sillyFormatCodeMap.put("LY14Y", "-Z,ZZ9.9999");
    sillyFormatCodeMap.put("LY15Y", "-Z,ZZ9.99999");
    sillyFormatCodeMap.put("LY16Y", "-Z,ZZ9.999999");
    sillyFormatCodeMap.put("LY17Y", "-Z,ZZ9.9999999");
    sillyFormatCodeMap.put("LY18Y", "-Z,ZZ9.99999999");
    sillyFormatCodeMap.put("PYN0N", "(Z,ZZZ)");
    sillyFormatCodeMap.put("PYN1Y", "(Z,ZZZ.9)");
    sillyFormatCodeMap.put("PYN2Y", "(Z,ZZZ.99)");
    sillyFormatCodeMap.put("PY10N", "(Z,ZZ9)");
    sillyFormatCodeMap.put("PY11Y", "(Z,ZZ9.9)");
    sillyFormatCodeMap.put("PY12Y", "(Z,ZZ9.99)");
    sillyFormatCodeMap.put("PY20N", "(Z,Z99)");
    sillyFormatCodeMap.put("PY21Y", "(Z,Z99.9)");
    sillyFormatCodeMap.put("PY22Y", "(Z,Z99.99)");
    sillyFormatCodeMap.put("RNN0N", "Z-");
    sillyFormatCodeMap.put("RN10N", "Z9-");
    sillyFormatCodeMap.put("RN11Y", "Z9.9-");
    sillyFormatCodeMap.put("RN12Y", "Z9.99-");
    sillyFormatCodeMap.put("RN13Y", "Z9.999-");
    sillyFormatCodeMap.put("RN14Y", "Z9.9999-");
    sillyFormatCodeMap.put("RN15Y", "Z9.99999-");
    sillyFormatCodeMap.put("RN16Y", "Z9.999999-");
    sillyFormatCodeMap.put("RN17Y", "Z9.9999999-");
    sillyFormatCodeMap.put("RN18Y", "Z9.99999999-");
    sillyFormatCodeMap.put("RN20N", "Z99-");
    sillyFormatCodeMap.put("RN30N", "Z999-");
    sillyFormatCodeMap.put("RN40N", "Z9999-");
    sillyFormatCodeMap.put("RN50N", "Z99999-");
    sillyFormatCodeMap.put("RN60N", "Z999999-");
    sillyFormatCodeMap.put("RN70N", "Z9999999-");
    sillyFormatCodeMap.put("RN80N", "Z99999999-");
    sillyFormatCodeMap.put("RYN0N", "Z,ZZZ-");
    sillyFormatCodeMap.put("RY10N", "Z,ZZ9-");
    sillyFormatCodeMap.put("RY11Y", "Z,ZZ9.9-");
    sillyFormatCodeMap.put("RY12Y", "Z,ZZ9.99-");
    sillyFormatCodeMap.put("RY13Y", "Z,ZZ9.999-");
    sillyFormatCodeMap.put("RY14Y", "Z,ZZ9.9999-");
    sillyFormatCodeMap.put("RY15Y", "Z,ZZ9.99999-");
    sillyFormatCodeMap.put("RY16Y", "Z,ZZ9.999999-");
    sillyFormatCodeMap.put("RY17Y", "Z,ZZ9.9999999-");
    sillyFormatCodeMap.put("RY18Y", "Z,ZZ9.99999999-");
    sillyFormatCodeMap.put("UNN0N", "Z");
    sillyFormatCodeMap.put("UN10N", "Z9");
    sillyFormatCodeMap.put("UN11Y", "Z9.9");
    sillyFormatCodeMap.put("UN12Y", "Z9.99");
    sillyFormatCodeMap.put("UN13Y", "Z9.999");
    sillyFormatCodeMap.put("UN14Y", "Z9.9999");
    sillyFormatCodeMap.put("UN15Y", "Z9.99999");
    sillyFormatCodeMap.put("UN16Y", "Z9.999999");
    sillyFormatCodeMap.put("UN17Y", "Z9.9999999");
    sillyFormatCodeMap.put("UN18Y", "Z9.99999999");
    sillyFormatCodeMap.put("UN20N", "Z99");
    sillyFormatCodeMap.put("UN30N", "Z999");
    sillyFormatCodeMap.put("UN40N", "Z9999");
    sillyFormatCodeMap.put("UN50N", "Z99999");
    sillyFormatCodeMap.put("UN60N", "Z999999");
    sillyFormatCodeMap.put("UN70N", "Z9999999");
    sillyFormatCodeMap.put("UN80N", "Z99999999");
    sillyFormatCodeMap.put("UYN0N", "Z,ZZZ");
    sillyFormatCodeMap.put("UY10N", "Z,ZZ9");
    sillyFormatCodeMap.put("UY11Y", "Z,ZZ9.9");
    sillyFormatCodeMap.put("UY12Y", "Z,ZZ9.99");
    sillyFormatCodeMap.put("UY13Y", "Z,ZZ9.999");
    sillyFormatCodeMap.put("UY14Y", "Z,ZZ9.9999");
    sillyFormatCodeMap.put("UY15Y", "Z,ZZ9.99999");
    sillyFormatCodeMap.put("UY16Y", "Z,ZZ9.999999");
    sillyFormatCodeMap.put("UY17Y", "Z,ZZ9.9999999");
    sillyFormatCodeMap.put("UY18Y", "Z,ZZ9.99999999");	
	}

	@Override
	public void writeDetails( MetadataNode recordsRoot, Writer fw, String generated) throws IOException {
		addCppIgnores();
		setIgnores();
		compareMode = recordsRoot.getName().equals("Compare");
		if(recordsRoot.getState() == ComparisonState.DIFF) {
			writeDiffReport(recordsRoot,fw);
		} else {
		writeHeader(generated, fw);
		writeSummary(recordsRoot,fw);
		writeViewSummaries(recordsRoot, fw);
		writeLookupSummaries(recordsRoot, fw);
		writeLRSummaries(recordsRoot, fw);
		if(compareMode == false) {
			writeExitSummaries(recordsRoot, fw);
			writeLfSummaries(recordsRoot, fw);
			writePfSummaries(recordsRoot, fw);
		}
			writeContent(recordsRoot,fw);
		}
		writeComparisonSummary(recordsRoot, fw);
	}
	
	private void writeDiffReport(MetadataNode recordsRoot, Writer fw) throws IOException {
		fw.write(String.format("\nVDP Differences\n"));
		fw.write(String.format(  "===============\n"));
        Iterator<FieldNodeBase> fi = recordsRoot.getChildren().iterator();
        while (fi.hasNext()) {
            FieldNodeBase n = (FieldNodeBase) fi.next();
			if(n.getState() == ComparisonState.DIFF && !n.getName().startsWith("Gene")) {
            	writeComponentDiffs(n, fw);
			}
        }
	}

	private void writeComponentDiffs(FieldNodeBase c, Writer fw) throws IOException {
		boolean diffs = false;
		Iterator<FieldNodeBase> fi = c.getChildren().iterator();
		fw.write(String.format("\n~%s\n", ((ContextNode) c).getContexString()));
		while (fi.hasNext()) {
			FieldNodeBase n = (FieldNodeBase) fi.next();
			int recordType = ((NumericFieldNode)n.getChildrenByName("Record Type")).getValue();
			if(recordType == VDPRecord.VDP_LOGICAL_RECORD && n.getState() == ComparisonState.DIFF) {
				diffs = writeLogicalRecordDiffs(n, fw);
			} else if(n.getState() == ComparisonState.DIFF) {
				diffs = true;
				writeComponentDiffEntires(n, fw);
			}
		}
		if(!diffs) {
			fw.write("  No differences\n");
		}
	}

	private void addCppIgnores() {
		ignoreTheseDiffs.put("Generation_lrCount", true); 
		ignoreTheseDiffs.put("Generation_inputFileCount", true); 
		ignoreTheseDiffs.put("Generation_lrFieldCount", true); 
		ignoreTheseDiffs.put("Generation_lrIndexFieldCount", true); 
		ignoreTheseDiffs.put("Generation_joinStepCount", true); 
		ignoreTheseDiffs.put("Generation_vdpByteCount", true); 
		ignoreTheseDiffs.put("Generation_recordCount", true); 
		ignoreTheseDiffs.put("View_Definition_outputPageSizeMax", true); 
		ignoreTheseDiffs.put("View_Definition_outputLineSizeMax", true); 
		ignoreTheseDiffs.put("Sources_columnId", true); 
		ignoreTheseDiffs.put("Lookup_Paths_valueLength", true); 
		ignoreTheseDiffs.put("Lookup_Paths_joinName", true); 
		ignoreTheseDiffs.put("Physical_Files_ddnameOutput", true); 
		ignoreTheseDiffs.put("Physical_Files_ddnameInput", true); 
		ignoreTheseDiffs.put("Physical_Files_minimumLength", true); 
		ignoreTheseDiffs.put("View_Output_File_textDelimId", true); 
		ignoreTheseDiffs.put("Column_Calculation_inputFileId", true); 
		ignoreTheseDiffs.put("Column_Calculation_sequenceNbr", true); 
		ignoreTheseDiffs.put("Column_Calculation_Stack_recordId", true); 
		ignoreTheseDiffs.put("Format_Filter_Stack_recordId", true); 
		ignoreTheseDiffs.put("Column_Sources_viewSrcLrId", true); 
		ignoreTheseDiffs.put("Sort_Keys_descOrdinalPosition", true); 
	}

	private void checkIfOldIsCpp(MetadataNode recordsRoot) {
		compareMode = recordsRoot.getName().equals("Compare");
		if(compareMode) {
			FieldNodeBase desc = recordsRoot.getChildrenByName("Generation").getChildrenByName("1_0_1").getChildrenByName("Description");
			cppCompare = ((StringFieldNode)desc).getDiffValue().contains("GVBMR91");
		}
	}

	private void writeComparisonSummary(MetadataNode recordsRoot, Writer fw) throws IOException {
		if(compareMode) {
			fw.write("\n\nComparison Results\n==================\n\n");
			fw.write(String.format("%-20s: %s\n", "Comparison mode", cppCompare ? "CPP" : "JAVA"));			
			fw.write(String.format("%-20s: %7d\n\n\n", "Number of diffs", numDiffs));
		}
	}

	private void writeHeader(String generated, Writer fw) throws IOException {
		fw.write(String.format("VDP Report: %s\n\n", generated));
	}

	private void writePfSummaries(MetadataNode recordsRoot, Writer fw) throws IOException {
		fw.write("\nPhysical Files\n");
		fw.write("==================\n");
		fw.write(String.format("%7s %-48s %-7s %8s %8s %7s %-48s\n", "ID", "Name", "Type", "InputDD", "OutputDD", "ExitID", "Parm"));
		fw.write(StringUtils.repeat('-', 64)+"\n");
		Iterator<PhysicalFile> pfi = Repository.getPhysicalFiles().getIterator();
		while (pfi.hasNext()) {
			PhysicalFile pf = pfi.next();
			fw.write(String.format("%7s %-48s %-7s %8s %8s %7d %-48s\n",pf.getComponentId(), pf.getName(), pf.getFileType(), pf.getInputDDName(), pf.getOutputDDName(), pf.getReadExitID(), pf.getReadExitIDParm()));
		}
	}

	private void writeLfSummaries(MetadataNode recordsRoot, Writer fw) throws IOException {
		fw.write("\nLogical Files\n");
		fw.write("==================\n");
		addStateColumIfCompareMode(fw);
		fw.write(String.format("%7s %-48s %-7s\n", "ID", "Name", "Num PFs"));
		fw.write(StringUtils.repeat('-', 64)+"\n");
		Iterator<LogicalFile> lfi = Repository.getLogicalFiles().getIterator();
		while (lfi.hasNext()) {
			LogicalFile lf = lfi.next();
			fw.write(String.format("%7s %-48s %-7d\n",lf.getID(), lf.getName(), lf.getNumberOfPFs()));
		}
	}

	private void writeExitSummaries(MetadataNode recordsRoot, Writer fw) throws IOException {
		fw.write("\nUser Exit Routines\n");
		fw.write("==================\n");
		if(Repository.getUserExits().size() > 0) {
			fw.write(String.format("%7s %-48s %-6s %-9s %8s %10s \n", "ID", "Name", "Type", "Optimized", "Language", "Executable"));
			fw.write(StringUtils.repeat('-', 93)+"\n");
			Iterator<UserExit> ei = Repository.getUserExits().getIterator();
			while (ei.hasNext()) {
				UserExit e = ei.next();
				fw.write(String.format("%7s %-48s %-6s %-9s %8s %10s \n",e.getComponentId(), e.getName(), e.getExitType().toString(), e.isOptimizable(), e.getProgramType(), e.getExecutable()));
			}
		} else {
			fw.write("<none>\n");
		}
	}

	private void writeLRSummaries(MetadataNode recordsRoot, Writer fw) throws IOException {
		Iterator<LrDetails> lrds = lrDetailsById.values().iterator();
		fw.write("\nLogical Record Summaries\n");
		fw.write("========================\n");
		addStateColumIfCompareMode(fw);
		fw.write(String.format("%7s %-48s %-6s %-9s %7s %7s %-48s\n", "ID", "Name", "Length", "NumFields", "KeyLen", "ExitId", "Parms"));
		fw.write(StringUtils.repeat('-', 95)+"\n");
		while (lrds.hasNext()) {
			LrDetails lrd = lrds.next();
			addStateValueIfCompareMode(fw, lrd.state);
			fw.write(String.format("%7d %-48s %6s %9s %7d %7d %-48s\n", lrd.id, lrd.name, lrd.length, lrd.numberOfFields, lrd.keyLen, lrd.lookupExitId, lrd.exitParms));
		}
	}

	private void addStateValueIfCompareMode(Writer fw, ComparisonState state) throws IOException {
		if(compareMode ) {
			if(state == ComparisonState.ORIGINAL && cppCompare) {
				fw.write(String.format("%-7s ", "RCGOnly"));
				//find the lr and propagate the state

			} else {
				fw.write(String.format("%-7s ", getRecordState(state)));
			}
		}
	}

	private void addStateColumIfCompareMode(Writer fw) throws IOException {
		if(cppCompare) {
			fw.write(String.format("%-7s ","State"));
		}
	}

	private String getRecordState(ComparisonState state) {
		switch (state) {
			case CHANGED:
				break;
			case DIFF:
				return "***";
			case IGNORED:
				break;
			case INSTANCE:
				break;
			case NEW:
				return "Old    ";
			case ORIGINAL:
				return "New    ";
			case RECIGNORE:
				return "RCGOnly";
			case CPPONLY:
				return "CPPOnly";
			case MAPPED:
				return "Mapped ";
			default:
				break;
		}
		return "";
	}

	private void writeLookupSummaries(MetadataNode recordsRoot, Writer fw) throws IOException {
		Iterator<LookupDetails> lkds = lookupDetailsById.values().iterator();
		fw.write("\nLookup Path Summaries\n");
		fw.write("=====================\n");
		fw.write(String.format("%7s %-48s %-5s %7s %7s %7s\n", "ID", "Name", "Steps", "SrcLR", "TrgLR", "TrgLF"));
		fw.write(StringUtils.repeat('-', 86)+"\n");
		while (lkds.hasNext()) {
			LookupDetails lkd = lkds.next();
			fw.write(String.format("%7d %-48s %5s %7d %7d %7d\n", lkd.id, lkd.name, lkd.numberOfSteps, lkd.sourceLR, lkd.targetLR, lkd.targetLF));
		}
	}

	private void writeViewSummaries(MetadataNode recordsRoot, Writer fw) throws IOException {
		Iterator<ViewDetails> vds = viewDetailsById.values().iterator();
		fw.write("View Summaries\n");
		fw.write("==============\n");
		addStateColumIfCompareMode(fw);
		fw.write(String.format("%7s %-48s %-8s %-4s %s\n", "ID", "Name", "Type", "Cols", "Sources"));
		fw.write(StringUtils.repeat('-', 78)+"\n");
		while (vds.hasNext()) {
			ViewDetails vd = vds.next();
			addStateValueIfCompareMode(fw, vd.state);
			fw.write(String.format("%7d %-48s %-8s %4d %7d\n", vd.id, vd.name, vd.viewType, vd.numberOfColumns, vd.numberOfSources));
		}
	}

	private void writeSummary(MetadataNode recordsRoot, Writer fw) throws IOException {
        Iterator<FieldNodeBase> fi = recordsRoot.getChildren().iterator();

		if(compareMode) {
			fw.write("Comparison Summary\n==================\n\n");
			fw.write("Source1: " + recordsRoot.getSource1() + "\n");
			fw.write("Source2: " + recordsRoot.getSource2() + "\n");
			fw.write("Differences: Source1 -> Source2 \n\n");
		} else {
			fw.write("Summary\n=======\n\n");
		}
		fw.write(String.format("%-22s: %7s\n", "Component", "Count"));
		fw.write(StringUtils.repeat('=', 31)+"\n");
		int numViews = 0;
        while (fi.hasNext()) {
            FieldNodeBase n = (FieldNodeBase) fi.next();
			if(n.getFieldNodeType() != FieldNodeType.VIEW) {
				fw.write(String.format("%-22s: %7d\n", n.getName(), n.getChildren().size()));
				if(n.getName().equals("Lookup_Paths")) {
					collectLookupDetails(n, fw);
				} else if(n.getName().equals("Logical_Records")) {
					collectLrDetails(n, fw, recordsRoot);
				} else if(n.getName().equals("Logical_Files")) {
					collectLfDetails(n, fw);
				} else if(n.getName().equals("LR_Fields")) {
					//collectLrFieldDetails(n, fw);
				}

			} else {
				numViews++;
				collectViewDetails(n, fw);
			}
		}
		fw.write(String.format("%-22s: %7d\n\n\n", "Views", numViews));
	}

	private void collectLfDetails(FieldNodeBase n, Writer fw) {
        Iterator<FieldNodeBase> fi = n.getChildren().iterator();
		int currentID = 0 ;
		LrDetails lrds = null;
        while (fi.hasNext()) {
            FieldNodeBase lr = (FieldNodeBase) fi.next();
			int id = ((NumericFieldNode)(lr.getChildrenByName("recordId"))).getValue();
			if(id != currentID) {
				lrds = new LrDetails();
				lrds.id = id;
				lrds.state = lr.getState();
				if(cppCompare && lrds.state == ComparisonState.DIFF && lrds.id > 900000) {
					lr.getChildrenByName("lrName").setState(ComparisonState.INSTANCE);
					lrds.state = ComparisonState.INSTANCE;
				}
				lrds.name = ((StringFieldNode)(lr.getChildrenByName("lrName"))).getValue();
				lrDetailsById.put(lrds.id, lrds);
				lrds.numberOfFields = Repository.getLogicalRecords().get(id).getValuesOfFieldsByID().size();
				lrds.keyLen = Repository.getLrKeyLen(id);
				lrds.lookupExitId = ((NumericFieldNode)(lr.getChildrenByName("exitPgmId"))).getValue(); 
				lrds.exitParms = ((StringFieldNode)(lr.getChildrenByName("exitStartup"))).getValue();
			}
		}
	}


	private void collectLrDetails(FieldNodeBase n, Writer fw, MetadataNode recordsRoot) {
        Iterator<FieldNodeBase> fi = n.getChildren().iterator();
		int currentID = 0 ;
		LrDetails lrds = null;
        while (fi.hasNext()) {
            FieldNodeBase lr = (FieldNodeBase) fi.next();
			int id = ((NumericFieldNode)(lr.getChildrenByName("RecordId"))).getValue();
			if(id != currentID) {
				lrds = new LrDetails();
				lrds.id = id;
				lrds.state = lr.getState();
				if(cppCompare && (lrds.state == ComparisonState.DIFF || lrds.state == ComparisonState.ORIGINAL) && lrds.id > 900000) {
					lr.getChildrenByName("Name").setState(ComparisonState.RECIGNORE);
					lrds.state = ComparisonState.RECIGNORE;
					ignoredLrs.add(id);
				}
				if(lrds.state == ComparisonState.ORIGINAL && cppCompare) {
					lr.getChildrenByName("Name").setState(ComparisonState.RECIGNORE);
					lrds.state = ComparisonState.RECIGNORE;
					ignoredLrs.add(id);
				}
				lrds.name = ((StringFieldNode)(lr.getChildrenByName("Name"))).getValue();
				lrDetailsById.put(lrds.id, lrds);
				lrds.numberOfFields = Repository.getLogicalRecords().get(id).getValuesOfFieldsByID().size();
				lrds.length = Repository.getLRLength(id);
				lrds.keyLen = Repository.getLrKeyLen(id);
				lrds.lookupExitId = ((NumericFieldNode)(lr.getChildrenByName("Lookup Exit ID"))).getValue(); 
				lrds.exitParms = ((StringFieldNode)(lr.getChildrenByName("Lookup Exit Parameters"))).getValue();
			}
		}
	}

	private void propagate(FieldNodeBase rec, ComparisonState newState) {
		Iterator<FieldNodeBase> ri = rec.getChildren().iterator();
		while (ri.hasNext()) {
			FieldNodeBase child = ri.next();
			child.setState(newState);
			if(child.getChildren().size() > 0) {
				propagate(child, newState);
			}
		}
	}

	private void collectLookupDetails(FieldNodeBase n, Writer fw) {
        Iterator<FieldNodeBase> fi = n.getChildren().iterator();
		int currentID = 0 ;
		int stepNum = 0;
		LookupDetails lkds = null;
        while (fi.hasNext()) {
            FieldNodeBase lk = (FieldNodeBase) fi.next();
			int id = ((NumericFieldNode)(lk.getChildrenByName("RecordId"))).getValue();
			if(id != currentID) {
				lkds = new LookupDetails();
				lkds.id = id;
				lkds.name = ((StringFieldNode)(lk.getChildrenByName("JoinName"))).getValue();
				lookupDetailsById.put(lkds.id, lkds);
				lkds.sourceLR = ((NumericFieldNode)(lk.getChildrenByName("SourceLrId"))).getValue();
				currentID = id;
			}
			lkds.numberOfSteps = ((NumericFieldNode)(lk.getChildrenByName("Sequence Number"))).getValue();
			lkds.targetLF = ((NumericFieldNode)(lk.getChildrenByName("Input File ID"))).getValue();
			lkds.targetLR = ((NumericFieldNode)(lk.getChildrenByName("TargetLrId"))).getValue();
		}
	}

	private void collectViewDetails(FieldNodeBase v, Writer fw) throws IOException {
        Iterator<FieldNodeBase> fi = v.getChildren().iterator();
		ViewDetails vds = new ViewDetails();
		vds.state = v.getState();
        while (fi.hasNext()) {
            FieldNodeBase n = (FieldNodeBase) fi.next();
			if(n.getName().equals("View_Definition")) {
				FieldNodeBase rec = n.getChildren().get(0);
				vds.name = ((StringFieldNode)(rec.getChildrenByName("Name"))).getValue();
				vds.id = ((NumericFieldNode)(rec.getChildrenByName("RecordId"))).getValue();
				vds.viewType = ((StringFieldNode)(rec.getChildrenByName("ViewType"))).getValue();
			} else if(n.getName().equals("Columns")) {
				vds.numberOfColumns = n.getChildren().size();
			} else if(n.getName().equals("Sources")) {
				vds.numberOfSources = n.getChildren().size();
			}		
		}
		viewDetailsById.put(vds.id, vds);
	}

	private void writeComponentSummary(MetadataNode recordsRoot, Writer fw) throws IOException {
        Iterator<FieldNodeBase> fi = recordsRoot.getChildren().iterator();
		fw.write("Summary\n=======\n\n");
		fw.write(String.format("%-20s: %7s\n", "Component", "Count"));
		fw.write(StringUtils.repeat('=', 29)+"\n");
		int numViews = 0;
        while (fi.hasNext()) {
            FieldNodeBase n = (FieldNodeBase) fi.next();
			if(n.getFieldNodeType() != FieldNodeType.VIEW) {
				fw.write(String.format("%-20s: %7d\n", n.getName(), n.getChildren().size()));
			} else {
				numViews++;
			}
		}
		fw.write(String.format("%-20s: %7d\n\n\n", "Views", numViews));
	}


	// private void writeContent(MetadataNode recordsRoot, Writer fw) throws IOException {
	// 	fw.write(String.format("\nRecord Level Reports\n"));
	// 	fw.write(String.format("====================\n"));
    //     Iterator<FieldNodeBase> fi = recordsRoot.getChildren().iterator();
    //     while (fi.hasNext()) {
    //         FieldNodeBase n = (FieldNodeBase) fi.next();
    //         writeComponents(n, fw);
    //         //writeFields(child, n, fw);
    //     }
	// }

	private void writeContent(MetadataNode recordsRoot, Writer fw) throws IOException {
		fw.write(String.format("\nVDP Entries\n"));
		fw.write(String.format(  "===========\n"));
        Iterator<FieldNodeBase> fi = recordsRoot.getChildren().iterator();
		writeComponents(recordsRoot.getChildrenByName("Control Records"), fw);
		writeComponents(recordsRoot.getChildrenByName("Physical Files"), fw);
		writeComponents(recordsRoot.getChildrenByName("Logical Records"), fw);
		FieldNodeBase lks = recordsRoot.getChildrenByName("Lookups");
		if(lks != null) {
			writeComponents(lks, fw);
		}
		writeComponents(recordsRoot.getChildrenByName("Views"), fw);
        // while (fi.hasNext()) {
        //     FieldNodeBase n = (FieldNodeBase) fi.next();
        //     writeComponents(n, fw);
        // }
	}


	private void writeComponents(FieldNodeBase c, Writer fw) throws IOException {
		Iterator<FieldNodeBase> fi = c.getChildren().iterator();
		fw.write(String.format("\n~%s\n", ((ContextNode) c).getContexString()));
		while (fi.hasNext()) {
			FieldNodeBase n = (FieldNodeBase) fi.next();
			writeComponent(n, fw);
		}
	}

	private void writeComponent(FieldNodeBase c, Writer fw) throws IOException {
		writeComponentEntries(c, fw);
	}
	

	private void writeComponentEntries(FieldNodeBase c, Writer fw) throws IOException {
		if(c.getName().equalsIgnoreCase("Lookup")) {
			//Lookups are structured differently
			writeLookup(c, fw);
		} else {
			Iterator<FieldNodeBase> fi = c.getChildren().iterator();
			FieldNodeBase nameNode = c.getChildrenByName("Name");
			String name = null;
			if(nameNode != null) {
				int recordId = ((NumericFieldNode)c.getChildrenByName("RecordId")).getValue();
				name = ((StringFieldNode)nameNode).getValue();
			}
			int recordType = ((NumericFieldNode)c.getChildrenByName("Record Type")).getValue();
			int recordId = ((NumericFieldNode)c.getChildrenByName("RecordId")).getValue();
			if(recordType == VDPRecord.VDP_LOGICAL_RECORD) {
				if(recordId < 900000 && !name.startsWith("Ref Generation LR")) {
					fw.write(String.format("\n%s (%d)\n", name, recordId));
					writeLogicalRecord(c, fw);
				}
			} else if(recordType == VDPRecord.VDP_VIEW) {
				if(recordId < 900000) {
					fw.write(String.format("\n%s (%d)\n", name, recordId));
					writeView(c, fw);
				}
			} else if(recordType == VDPRecord.VDP_PHYSICAL_FILE) {
				if(recordId < 900000) {
					fw.write(String.format("\n%s (%d)\n", name, recordId));
					writePFProperties(this, c, fw);
				}

			} else if(recordType == VDPRecord.VDP_CONTROL) {
				fw.write(String.format("\n%s (%d)\n", name, recordId));
				writeControlRecord(c, fw);
			} else if(recordType == VDPRecord.VDP_LOOKUP) {
				fw.write(String.format("\n%s (%d)\n", name, recordId));
				writeLookup(c, fw);
			} else {
	//		    fw.write(String.format("\n%s (%d)\n", name, recordId));
			}
			// while (fi.hasNext()) {
			// 	FieldNodeBase n = (FieldNodeBase) fi.next();
			// 	preCheckAndChangeRowState(n);
		// }
		}
	}

	private void writeLookup(FieldNodeBase c, Writer fw) throws IOException {
		writeFieldNameValuePairWithOveride(c.getChildrenByName("Name"), INDENT,"Name", fw, compareMode);
		writeFieldNameValuePairWithOveride(c.getChildrenByName("RecordId"), INDENT,"ID", fw, compareMode);
		ContextNode steps = (ContextNode) c.getChildrenByName("Steps");
		fw.write(String.format("  %s\n", steps.getContexString()));
		Iterator<FieldNodeBase> stepi = steps.getChildren().iterator();
		while (stepi.hasNext()) {
			ContextNode step = (ContextNode) stepi.next();
			writeLookupStep(step, fw);
		}
	}

	private void writeLookupStep(ContextNode step, Writer fw) throws IOException {
		fw.write(String.format("%s%s\n", DINDENT, step.getContexString()));
		LogicalRecord targlr = Repository.getLogicalRecords().get(((NumericFieldNode)step.getChildrenByName("Target LR ID")).getValue());
		writeManualField(INDENT, "  Target LR", targlr.getName(), fw, compareMode);
		LogicalFile targlf = Repository.getLogicalFiles().get(((NumericFieldNode)step.getChildrenByName("Target LF ID")).getValue());
		if(targlf != null) {
			writeManualField(INDENT, "  Target LF", targlf.getName(), fw, compareMode);
		} else {
			writeManualField(INDENT, "  Target LF", "not found", fw, compareMode);
		}
		ContextNode sources = (ContextNode) step.getChildrenByName("Sources");
		Iterator<FieldNodeBase> srci = sources.getChildren().iterator();
		while (srci.hasNext()) {
			ContextNode src = (ContextNode) srci.next();
			fw.write(String.format("%s%s\n", DINDENT, src.getContexString()));
			writeLookupSource(src, fw);
		}
	}

	private void writeLookupSource(ContextNode source, Writer fw) throws IOException {
		FieldNodeBase record = source.getChildren().get(0);
		//Details here depend on derived source type
		StringFieldNode sym = (StringFieldNode)record.getChildrenByName("SymbolicName");
		NumericFieldNode field = (NumericFieldNode) record.getChildrenByName("FieldId");
		if(field.getValue() > 0) {
			NumericFieldNode srclrid = (NumericFieldNode)record.getChildrenByName("SourceLrId");
			LogicalRecord sourcelr = Repository.getLogicalRecords().get(srclrid.getValue());
			writeManualField(INDENT, "    Source LR", sourcelr.getName(), fw, compareMode);
			LRField lrfield = Repository.getFields().get(field.getValue());
			writeManualField(INDENT, "    Field", lrfield.getName(), fw, compareMode);
		} else if (sym.getValue().length() > 0) {
			writeManualField(INDENT, "    Symbol", sym.getValue(), fw, compareMode);
		} else {
			StringFieldNode val = (StringFieldNode)record.getChildrenByName("Value");
			writeManualField(INDENT, "    Constant", val.getValue(), fw, compareMode);
		}
		writeLookupSourceAttributeDiffs(fw, record);
	}

	private void writeLookupDiffs(FieldNodeBase c, Writer fw) throws IOException {
		writeFieldNameValuePairWithOveride(c.getChildrenByName("Name"), INDENT,"Name", fw, compareMode);
		writeFieldNameValuePairWithOveride(c.getChildrenByName("RecordId"), INDENT,"ID", fw, compareMode);
		ContextNode steps = (ContextNode) c.getChildrenByName("Steps");
		fw.write(String.format("  %s\n", steps.getContexString()));
		Iterator<FieldNodeBase> stepi = steps.getChildren().iterator();
		while (stepi.hasNext()) {
			ContextNode step = (ContextNode) stepi.next();
			if(step.isNotInstance()) {
				writeLookupStepDiffs(step, fw);
			}
		}
	}

	private void writeLookupStepDiffs(ContextNode step, Writer fw) throws IOException {
		fw.write(String.format("%s%s\n", DINDENT, step.getContexString()));
		NumericFieldNode targlrn = (NumericFieldNode)step.getChildrenByName("Target LR ID");
		if(targlrn.isNotInstance()) {
			LogicalRecord newtarglr = Repository.getLogicalRecords().get(targlrn.getValue());
			LogicalRecord oldtarglr = Repository.getLogicalRecords().get(targlrn.getDiffValue());
			writeManualFieldDiff(INDENT, "  Target LR", oldtarglr.getName(), newtarglr.getName(), fw);
		}
		NumericFieldNode targlfn = (NumericFieldNode)step.getChildrenByName("Target LF ID");
		if(targlfn.isNotInstance()) {
			LogicalRecord newtarglf = Repository.getLogicalRecords().get(targlfn.getValue());
			LogicalRecord oldtarglf = Repository.getLogicalRecords().get(targlfn.getDiffValue());
			writeManualFieldDiff(INDENT, "  Target LR", oldtarglf.getName(), newtarglf.getName(), fw);
		}
		// if(targlfn != null) {
		// 	writeManualField(INDENT, "  Target LF", targlf.getName(), fw, compareMode);
		// } else {
		// 	writeManualField(INDENT, "  Target LF", "not found", fw, compareMode);
		// }
		ContextNode sources = (ContextNode) step.getChildrenByName("Sources");
		Iterator<FieldNodeBase> srci = sources.getChildren().iterator();
		while (srci.hasNext()) {
			ContextNode src = (ContextNode) srci.next();
			if(src.isNotInstance()) {
				fw.write(String.format("%s%s\n", DINDENT, src.getContexString()));
				writeLookupSourceDiffs(src, fw);
			}
		}
	}

	private void writeLookupSourceDiffs(ContextNode source, Writer fw) throws IOException {
		FieldNodeBase record = source.getChildren().get(0);
		//Details here depend on derived source type
		StringFieldNode sym = (StringFieldNode)record.getChildrenByName("SymbolicName");
		NumericFieldNode field = (NumericFieldNode) record.getChildrenByName("FieldId");
		if(field.isNotInstance()) {
			//new 0    old > 0 - now sym or const
			//new > 0  old = 0 - was sum or const
			//new > 0  old > 0 - new field
			if(field.getValue() > 0 && field.getDiffValue() > 0) {
				NumericFieldNode srclrid = (NumericFieldNode)record.getChildrenByName("SourceLrId");
				LogicalRecord newsourcelr = Repository.getLogicalRecords().get(srclrid.getValue());
				if(srclrid.isNotInstance()) {
					LogicalRecord oldsourcelr = Repository.getLogicalRecords().get(srclrid.getDiffValue());
					writeManualFieldDiff(INDENT, "  Source LR", oldsourcelr.getName(), newsourcelr.getName(), fw);
				}
				LRField lrfield = Repository.getFields().get(field.getValue());
				if(field.isNotInstance()) {
					LRField newsourcelrf = newsourcelr.findFromFieldsByID(field.getValue());
					LRField oldsourcelrf = newsourcelr.findFromFieldsByID(field.getDiffValue());
					writeManualFieldDiff(INDENT, "  Field",  oldsourcelrf != null ? oldsourcelrf.getName() : "", newsourcelrf != null ? newsourcelrf.getName() : "NEW", fw);
				}
			} else { //Can't new and old be 0 or there is not DIFF
				if(field.getValue() > 0) {
					NumericFieldNode srclrid = (NumericFieldNode)record.getChildrenByName("SourceLrId");
					LogicalRecord newsourcelr = Repository.getLogicalRecords().get(srclrid.getValue());
					LRField newsourcelrf = newsourcelr.findFromFieldsByID(field.getValue());
					if (sym.getValue().length() > 0) {
						writeManualField(INDENT, "    Symbol", sym.getValue(), fw, compareMode);
					} else {
						StringFieldNode val = (StringFieldNode)record.getChildrenByName("Value");
						String old = String.format("%s.%s", newsourcelr.getName(), newsourcelrf.getName());
						writeManualFieldDiff(INDENT, "",  old, "Constant " + val.getDiffValue(), fw);
					}
				} else {
					if (sym.getValue().length() > 0) {
						writeManualField(INDENT, "    Symbol", sym.getValue(), fw, compareMode);
					} else {
						StringFieldNode val = (StringFieldNode)record.getChildrenByName("Value");
						writeManualField(INDENT, "    Constant", val.getValue(), fw, compareMode);
					}

				}
			}
		} else if (sym.getValue().length() > 0) {
			writeManualField(INDENT, "    Symbol", sym.getValue(), fw, compareMode);
		} else {
			StringFieldNode val = (StringFieldNode)record.getChildrenByName("Value");
			writeManualField(INDENT, "    Constant", val.getValue(), fw, compareMode);
		}
		writeLookupSourceAttributeDiffs(fw, record);
        //    JoinName             SAFR_VDPDIFF_Test_Case_037_Target_from_Source
        //    StepNumber           1
        //    TargetLrId           1962
        //    SourceLrId           1960
        //    FieldId              108266
        //    Datatype             ALPHANUMERIC
        //    Signed               False
        //    StartPosition        0
        //    FieldLength          5
        //    OrdinalPosition      1
        //    DecimalCount         0
        //    Rounding             0
        //    DateTimeFormat       NONE
        //    Justification        LEFT
        //    Mask                 
        //    ValueLength          0
        //    Value                
        //    SymbolicName         
	}

	private void writeLookupSourceAttributeDiffs(Writer fw, FieldNodeBase record) throws IOException {
		FieldNodeBase dtn = record.getChildrenByName("Datatype");
		FieldNodeBase fln = record.getChildrenByName("FieldLength");
		FieldNodeBase dtfn = record.getChildrenByName("DateTimeFormat");
		FieldNodeBase rn = record.getChildrenByName("Rounding");
		FieldNodeBase dcn = record.getChildrenByName("DecimalCount");
		FieldNodeBase sn = record.getChildrenByName("Signed");
		StringFieldNode rmn = (StringFieldNode) record.getChildrenByName("Mask");
		boolean diff = false;
		diff = diff || dtn.isNotInstance();
		diff = diff || fln.isNotInstance();
		diff = diff || dtfn.isNotInstance();
		diff = diff || rn.isNotInstance();
		diff = diff || dcn.isNotInstance();
		diff = diff || sn.isNotInstance();
		diff = diff || rmn.isNotInstance();
		if(diff) {
			fw.write("      Data Attributes\n");
			writeFieldNameValuePairWithOveride(dtn, DDDINDENT,"Data Type", fw, compareMode);
			writeFieldNameValuePairWithOveride(fln, DDDINDENT,"Length", fw, compareMode);
			writeFieldNameValuePairWithOveride(dtfn, DDDINDENT,"Date/Time Format", fw, compareMode);
			writeFieldNameValuePairWithOveride(rn, DDDINDENT,"Scale Factor", fw, compareMode);
			writeFieldNameValuePairWithOveride(dcn, DDDINDENT,"Decimal Places", fw, compareMode);
			writeFieldNameValuePairWithOveride(sn, DDDINDENT,"Signed", fw, compareMode);
			if(rmn.isNotInstance()) {
				String newrm = sillyFormatCodeMap.get(rmn.getValue());
				String oldrm = sillyFormatCodeMap.get(rmn.getDiffValue());
				writeManualFieldDiff(DDINDENT, "Numeric Mask", oldrm, newrm, fw);
			}
		}
	}

	private void writeControlRecord(FieldNodeBase c, Writer fw) throws IOException {
		writeFieldNameValuePairWithOveride(c.getChildrenByName("Name"), INDENT,"Name", fw, compareMode);
		writeFieldNameValuePairWithOveride(c.getChildrenByName("FirstFiscalMonth"), INDENT,"First Fiscal Month", fw, compareMode);
		writeFieldNameValuePairWithOveride(c.getChildrenByName("BeginningPeriod"), INDENT,"Beginning Period", fw, compareMode);
		writeFieldNameValuePairWithOveride(c.getChildrenByName("EndingPeriod"), INDENT,"Ending Period", fw, compareMode);
	}

	private void writeComponentDiffEntires(FieldNodeBase c, Writer fw) throws IOException {
		Iterator<FieldNodeBase> fi = c.getChildren().iterator();
		FieldNodeBase nameNode = c.getChildrenByName("Name");
		String name = null;
		if(nameNode != null) {
		 	int recordId = ((NumericFieldNode)c.getChildrenByName("RecordId")).getValue();
			name = ((StringFieldNode)nameNode).getValue();
		}
		int recordType = ((NumericFieldNode)c.getChildrenByName("Record Type")).getValue();
		int recordId = ((NumericFieldNode)c.getChildrenByName("RecordId")).getValue();
		if(recordType == VDPRecord.VDP_VIEW) {
			if(recordId < 900000) {
		    	fw.write(String.format("\n%s (%d)\n", name, recordId));
				ViewDiffTextWriter.writeViewPropertyDiffs(this, c, fw);
			}
		} else if(recordType == VDPRecord.VDP_PHYSICAL_FILE) {
			if(recordId < 900000) {
		    	fw.write(String.format("\n%s (%d)\n", name, recordId));
				writePFProperties(this, c, fw);
			}
		} else if(recordType == VDPRecord.VDP_CONTROL) {
			fw.write(String.format("\n%s (%d)\n", name, recordId));
			writeControlRecord(c, fw);
		} else if(recordType == VDPRecord.VDP_LOOKUP) {
			fw.write(String.format("\n%s (%d)\n", name, recordId));
			writeLookupDiffs(c, fw);
		}
	}

	
    private boolean writeLogicalRecordDiffs(FieldNodeBase r, Writer fw) throws IOException {
		boolean diff = false;
		int recordId = ((NumericFieldNode)r.getChildrenByName("RecordId")).getValue();
		StringFieldNode nn = (StringFieldNode) r.getChildrenByName("Name");
		String name = nn.getName();
		if(recordId < 900000 && !name.startsWith("Ref Generation LR")) {
			NumericFieldNode exidn = (NumericFieldNode) r.getChildrenByName("Lookup Exit ID");
			StringFieldNode epn = (StringFieldNode) r.getChildrenByName("Lookup Exit Parameters");
			FieldNodeBase fieldsContext = r.getChildrenByName("Fields");
			FieldNodeBase ndxContext = r.getChildrenByName("Indexes");
			diff = diff | nn.isNotInstance();
			diff = diff | exidn.isNotInstance();
			diff = diff | epn.isNotInstance();
			diff = diff | fieldsContext.isNotInstance();
			diff = diff | ndxContext.isNotInstance();

			if(diff) {
				fw.write(String.format("\n%s (%d)\n", nn.getValue(), recordId));
				writeFieldNameValuePairWithOveride(nn, INDENT,"Name", fw, compareMode);
				if(exidn.isNotInstance()) {
					UserExit ex = Repository.getUserExits().get(exidn.getValue());
					UserExit oldex = Repository.getUserExits().get(exidn.getDiffValue());
					writeManualFieldDiff(INDENT, "Lookup Exit", oldex != null ? oldex.getName() : "", ex != null ? ex.getName() : "", fw);
				}
				writeFieldNameValuePairWithOveride(epn, INDENT,"Lookup Exit Params", fw, compareMode);
				if(fieldsContext.isNotInstance()) {
					fw.write(String.format("  %s\n", ((ContextNode) fieldsContext).getContexString()));
					writeLRFields(fieldsContext, fw);
				} 
				if(ndxContext.isNotInstance()) {
					fw.write(String.format("  %s\n", ((ContextNode) ndxContext).getContexString()));
				}
			}
		}
		return diff;
	}

	private void writePFProperties(VDPTextWriter vdpTextWriter, FieldNodeBase c, Writer fw) throws IOException {
		writeFieldNameValuePairWithOveride(c.getChildrenByName("Name"), INDENT,"Name", fw, compareMode);
		writeFieldNameValuePairWithOveride(c.getChildrenByName("LogicalFilename"), INDENT,"Logical Filename", fw, compareMode);
		writeFieldNameValuePairWithOveride(c.getChildrenByName("FileType"), INDENT,"File Type", fw, compareMode);
		StringFieldNode acmn = (StringFieldNode) c.getChildrenByName("AccessMethod");
		writeFieldNameValuePairWithOveride(acmn, INDENT,"Access Method", fw, compareMode);
		NumericFieldNode exidn = (NumericFieldNode) c.getChildrenByName("ReadExitID");
		StringFieldNode epn = (StringFieldNode) c.getChildrenByName("ReadExitIDParm");
		UserExit ex = Repository.getUserExits().get(exidn.getValue());
		if(compareMode && exidn.isNotInstance()) {
			UserExit oldex = Repository.getUserExits().get(exidn.getDiffValue());
			writeManualFieldDiff(INDENT, "Read Exit", oldex != null ? oldex.getName() : "", ex != null ? ex.getName() : "", fw);
		} else {
			writeManualField(INDENT, "Read Exit", ex != null ? ex.getName() : "", fw, compareMode);
		}
		writeFieldNameValuePairWithOveride(epn, INDENT,"Read Exit Parameters", fw, compareMode);

		if(acmn.getValue().equalsIgnoreCase("DB2SQ")) {
			writeFieldNameValuePairWithOveride(c.getChildrenByName("DatabaseConnection"), INDENT,"Db2 Subsystem", fw, compareMode);
			writeFieldNameValuePairWithOveride(c.getChildrenByName("InputDDName"), INDENT,"DDName", fw, compareMode);
			writeFieldNameValuePairWithOveride(c.getChildrenByName("SqlText"), INDENT,"Sql Text", fw, compareMode);
		} else {
			writeFieldNameValuePairWithOveride(c.getChildrenByName("InputDDName"), INDENT,"Input DDName", fw, compareMode);
			writeFieldNameValuePairWithOveride(c.getChildrenByName("DataSetName"), INDENT,"Data Set Name", fw, compareMode);
			writeFieldNameValuePairWithOveride(c.getChildrenByName("MinimumLength"), INDENT,"Min Record Length", fw, compareMode);
			writeFieldNameValuePairWithOveride(c.getChildrenByName("MaximumLength"), INDENT,"Max Record Length", fw, compareMode);
			writeFieldNameValuePairWithOveride(c.getChildrenByName("OutputDDName"), INDENT,"Output DDName", fw, compareMode);
			writeFieldNameValuePairWithOveride(c.getChildrenByName("Recfm"), INDENT,"RECFM", fw, compareMode);
			writeFieldNameValuePairWithOveride(c.getChildrenByName("Lrecl"), INDENT,"LRECL", fw, compareMode);
		}
	}

	private void writeLogicalRecord(FieldNodeBase r, Writer fw) throws IOException {
//		writeFields(r, fw);
		writeFieldNameValuePairWithOveride(r.getChildrenByName("Name"), INDENT,"Name", fw, compareMode);
		NumericFieldNode prin = (NumericFieldNode) r.getChildrenByName("Primary Key Index");
		NumericFieldNode exidn = (NumericFieldNode) r.getChildrenByName("Lookup Exit ID");
		StringFieldNode epn = (StringFieldNode) r.getChildrenByName("Lookup Exit Parameters");
		UserExit ex = Repository.getUserExits().get(exidn.getValue());
		if(compareMode && exidn.isNotInstance()) {
			UserExit oldex = Repository.getUserExits().get(exidn.getDiffValue());
			writeManualFieldDiff(INDENT, "Lookup Exit", oldex != null ? oldex.getName() : "", ex != null ? ex.getName() : "", fw);
		} else {
			writeManualField(INDENT, "Lookup Exit", ex != null ? ex.getName() : "", fw, compareMode);
		}
		writeFieldNameValuePairWithOveride(epn, INDENT,"Lookup Exit Params", fw, compareMode);
		FieldNodeBase fieldsContext = r.getChildrenByName("Fields");
		fw.write(String.format("  %s\n", ((ContextNode) fieldsContext).getContexString()));
		writeLRFields(fieldsContext, fw);
		//writeContext(fieldsContext, fw);
		FieldNodeBase ndxContext = r.getChildrenByName("Indexes");
		fw.write(String.format("  %s\n", ((ContextNode) ndxContext).getContexString()));
		//writeContext(ndxContext, fw);
	}

	private void writeLRFields(FieldNodeBase fieldsContext, Writer fw) throws IOException {
		Iterator<FieldNodeBase> fi = fieldsContext.getChildren().iterator();
		while(fi.hasNext()) {
			writeLRField(fi.next(), fw);
		}
	}

	private void writeLRField(FieldNodeBase f, Writer fw) throws IOException {
		writeFieldNameValuePairWithOveride(f.getChildrenByName("Name"), INDENT,"Name", fw, compareMode);
		writeFieldNameValuePairWithOveride(f.getChildrenByName("Data Type"), DINDENT,"Data Type", fw, compareMode);
		writeFieldNameValuePairWithOveride(f.getChildrenByName("Fixed Position"), DINDENT,"Position", fw, compareMode);
		writeFieldNameValuePairWithOveride(f.getChildrenByName("Length"), DINDENT,"Length", fw, compareMode);
		writeFieldNameValuePairWithOveride(f.getChildrenByName("DateTimeFormat"), DINDENT,"Date/Time format", fw, compareMode);
		writeFieldNameValuePairWithOveride(f.getChildrenByName("Signed"), DINDENT,"Signed", fw, compareMode);
		writeFieldNameValuePairWithOveride(f.getChildrenByName("Decimal Places"), DINDENT,"Decimal Places", fw, compareMode);
		writeFieldNameValuePairWithOveride(f.getChildrenByName("Scaling Factor"), DINDENT,"Scaling", fw, compareMode);
	}

	private void writeView(FieldNodeBase view, Writer fw) throws IOException {
		boolean writeView = true;
		if(compareMode) {
			if(view.getState() == ComparisonState.DIFF) {
				ViewDiffTextWriter.writeViewPropertyDiffs(this, view, fw);
			}
		} else {
			writeViewProperties(view, fw);
		}
	}

	private void writeViewProperties(FieldNodeBase view, Writer fw) throws IOException {
		writeFieldNameValuePairWithOveride(view.getChildrenByName("View ID"), INDENT,"View ID", fw, compareMode);
		writeFieldNameValuePairWithOveride(view.getChildrenByName("Name"), INDENT,"Name", fw, compareMode);
		String vtype = ((StringFieldNode)view.getChildrenByName("ViewType")).getValue();
		writeFieldNameValuePairWithOveride(view.getChildrenByName("ViewType"), INDENT,"View Phase", fw, compareMode);

		writeFieldNameValuePairWithOveride(view.getChildrenByName("OutputPageSizeMax"), INDENT,"Lines Per Page", fw, compareMode);
		writeFieldNameValuePairWithOveride(view.getChildrenByName("OutputLineSizeMax"), INDENT,"Report Width", fw, compareMode);
		//Need some juggling here in case there is a diff
		NumericFieldNode crnum = (NumericFieldNode)view.getChildrenByName("ControlRecordId");
		String crName = Repository.getControlRecords().get(crnum.getValue()).getName();
		if(compareMode) {
			if(crnum.getState() == ComparisonState.DIFF){
				String crNameDiff = Repository.getControlRecords().get(crnum.getDiffValue()).getName();
				writeManualFieldDiff(INDENT, "Control Record", crName, crNameDiff, fw);
			}
		} else {
			writeManualField(INDENT, "Control Record", crName, fw, compareMode);
		}
		
		//There is always an extract phase - there may be a format phase too
		writeExtractPhase(view, fw, compareMode);
		if(vtype.equalsIgnoreCase("Summary") || vtype.equalsIgnoreCase("Detail")) {
			writeFormatPhase(view, fw, compareMode);
		}
		writeViewSources(view, fw, compareMode);
		writeViewColumns(view, fw, compareMode);
	}

	private void writeViewColumns(FieldNodeBase view, Writer fw, boolean compareMode) throws IOException {
		writeSubheading("Column Properties", fw);
		ContextNode vcs = (ContextNode) view.getChildrenByName("Columns");
		Iterator<FieldNodeBase> vci = vcs.getChildren().iterator();
		while (vci.hasNext()) {
			FieldNodeBase vc = vci.next();
			writeSubheading(INDENT + "Column Data", fw);
			writeViewColumn(vc, fw, compareMode);
		}
	}

	private void writeViewColumn(FieldNodeBase vc, Writer fw, boolean compareMode) throws IOException {
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("Name"), DDINDENT,"Name", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("OrdinalPosition"), DDINDENT,"Ordinal Position", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("HeaderLine1"), DDINDENT,"Heading 1", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("HeaderLine2"), DDINDENT,"Heading 2", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("HeaderLine3"), DDINDENT,"Heading 3", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("StartPosition"), DDINDENT,"Start Position", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("DataType"), DDINDENT,"Data Type", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("DateCode"), DDINDENT,"Date/Time Format", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("FieldLength"), DDINDENT,"Length", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("JustifyId"), DDINDENT,"Data Alignment", fw, compareMode);
		String hidden = ((StringFieldNode)vc.getChildrenByName("Hidden")).getValue();
		writeManualField(DDINDENT, "Visible", hidden.equals("1") ? "False" : "True", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("SpacesBeforeColumn"), DDINDENT,"Spaces before column", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("HeaderJustifyId"), DDINDENT,"Header Alignment", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("DecimalCount"), DDINDENT,"Decimal Places", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("Rounding"), DDINDENT,"Scaling Factor", fw, compareMode);
		writeFieldNameValuePairWithOveride(vc.getChildrenByName("Signed"), DDINDENT,"Signed Flag", fw, compareMode);
		String rm = sillyFormatCodeMap.get(vc.getChildrenByName("ReportMask"));
		writeManualField(DDINDENT, "Numeric Mask", rm != null ? rm : "", fw, compareMode);
		StringFieldNode calc = (StringFieldNode) vc.getChildrenByName("Calculation");
		if(calc != null) {
			writeFieldNameValuePairWithOveride(calc, VDPTextWriter.DDINDENT,"Calculation", fw, compareMode);
		}
		StringFieldNode stt = (StringFieldNode)(vc.getChildrenByName("SubtotalType"));
		writeManualField(VDPTextWriter.DDINDENT, "SubtotalType", stt.getValue(), fw, compareMode);
		String extractArea = ((StringFieldNode)vc.getChildrenByName("ExtractArea")).getValue();
		if(extractArea.equalsIgnoreCase("Sortkey")) {
			ContextNode sk = (ContextNode) vc.getChildrenByName("SortKey");
			writeSortKey(sk, fw, compareMode);
		}
		ContextNode vccsn = (ContextNode) vc.getChildrenByName("ColumnSources");
		writeViewColumnSources(vccsn, fw, compareMode);
		//Probably only want this when source is logic text?
		// StringFieldNode logic = (StringFieldNode) vc.getChildrenByName("LogicText");
		// writeManualField(VDPTextWriter.DDDINDENT, "Logic Text", logic.getValue(), fw, compareMode);

	}
	void writeSortKey(FieldNodeBase sk, Writer fw, boolean compareNode) throws IOException {
		writeSubheading(DINDENT + "Sort Key Properties", fw);
		FieldNodeBase skRecord = sk.getChildren().get(0);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("Sequence Number"), DDDINDENT,"Sort Key Number", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("Sortorder"), DDDINDENT,"Sort Sequence", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SortKeyDataType"), DDDINDENT,"Data Type", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SortKeyDateTimeFormat"), DDDINDENT,"Date/Time Format", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SkFieldLength"), DDDINDENT,"Length", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SkDecimalCount"), DDDINDENT,"Decimal Places", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SortKeySigned"), DDDINDENT,"Signed", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SortDisplay"), DDDINDENT,"Display Mode", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("Label"), DDDINDENT,"Label", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SortBreakFooterOption"), DDDINDENT,"Footer Label", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SortBreakHeaderOption"), DDDINDENT,"Header Option", fw, compareMode);
		writeFieldNameValuePairWithOveride(skRecord.getChildrenByName("SortBreakFooterOption"), DDDINDENT,"Footer Option", fw, compareMode);
	}

	private void writeViewColumnSources(ContextNode vccsn, Writer fw, boolean compareMode2) throws IOException {
		writeSubheading(DINDENT + "Column Sources", fw);
		Iterator<FieldNodeBase> vcsi = vccsn.getChildren().iterator();
		while (vcsi.hasNext()) {
			FieldNodeBase vcs = vcsi.next();
		
			//switch on source type and vary what is printed
			String srcType = ((StringFieldNode)vcs.getChildrenByName("SourceType")).getValue();
			switch(srcType) {
				case "CONSTANT":
					writeManualField(DDDINDENT, "Column Source Type", "Constant", fw, compareMode);
					writeFieldNameValuePairWithOveride(vcs.getChildrenByName("SrcValue"), DDDINDENT,"Value", fw, compareMode);
					break;
				case "EVENTLR": {
					writeManualField(DDDINDENT, "Column Source Type", "Source File Field", fw, compareMode);
					
					int lrfid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrFieldId")).getValue();
					String fieldName = Repository.getFields().get(lrfid).getName();
					writeManualField(DDDINDENT, "Column Source Field", fieldName, fw, compareMode);
				}
				break;
				case "FRMLA":
				case "LOGICTEXT":
					writeManualField(DDDINDENT, "Column Source Type", srcType, fw, compareMode);
					StringFieldNode logic = (StringFieldNode) vcs.getChildrenByName("LogicText");
					writeManualField(VDPTextWriter.DDDINDENT, "Logic Text", logic.getValue(), fw, compareMode);
					break;
				case "LOOKUP": {
					int joinid = ((NumericFieldNode)vcs.getChildrenByName("SrcJoinId")).getValue();
					int lrid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrId")).getValue();
					int lrfid = ((NumericFieldNode)vcs.getChildrenByName("ViewSrcLrFieldId")).getValue();
					writeManualField(DDDINDENT, "Column Source Type", "Lookup Field", fw, compareMode);
					String jn = Repository.getLookups().get(joinid).getName();
					writeManualField(DDDINDENT, "Lookup Path", jn, fw, compareMode);
					String fieldName = Repository.getFields().get(lrfid).getName();
					writeManualField(VDPTextWriter.DDDINDENT, "Lookup Field", fieldName, fw, compareMode);
				}
					break;
			}
			
		}
	}

	void writeViewSources(FieldNodeBase view, Writer fw, boolean compareMode) throws IOException {
		writeSubheading("View Sources", fw);
		ContextNode vss = (ContextNode) view.getChildrenByName("Sources");
		if(compareMode) {
			Iterator<FieldNodeBase> vsi = vss.getChildren().iterator();
			while (vsi.hasNext()) {
				FieldNodeBase vs = vsi.next();
				int lrid = ((NumericFieldNode)vs.getChildrenByName("SourceLRID")).getValue();
				currentViewLR = Repository.getLogicalRecords().get(lrid);
				writeManualField(DINDENT, "Logical Record", currentViewLR.getName(), fw, compareMode);
				int lfid = ((NumericFieldNode)vs.getChildrenByName("Input File ID")).getValue();
				currentViewLF = Repository.getLogicalFiles().get(lfid);
				writeManualField(DINDENT, "Logical File", currentViewLF.getName(), fw, compareMode);
			}
		} else {
			Iterator<FieldNodeBase> vsi = vss.getChildren().iterator();
			while (vsi.hasNext()) {
				FieldNodeBase vs = vsi.next();
				int lrid = ((NumericFieldNode)vs.getChildrenByName("SourceLRID")).getValue();
				currentViewLR = Repository.getLogicalRecords().get(lrid);
				writeManualField(DINDENT, "Logical Record", currentViewLR.getName(), fw, compareMode);
				int lfid = ((NumericFieldNode)vs.getChildrenByName("Input File ID")).getValue();
				currentViewLF = Repository.getLogicalFiles().get(lfid);
				writeManualField(DINDENT, "Logical File", currentViewLF.getName(), fw, compareMode);
			
				
			}
		}
	}

	void writeExtractPhase(FieldNodeBase view, Writer fw, boolean compareMode2) throws IOException {
		//For diff tree to work we need to add the context node with the diff state
		//So this needs to be done at reader stage when building the tree
		//This means the manual stuff will disappear?

		//Format of this should change to follow the workbench
		//Record Aggregation section
		//Output Record Limit section
		ContextNode ext = (ContextNode) view.getChildrenByName("Extract Phase");
		writeContext(ext, fw);
		StringFieldNode aggf = (StringFieldNode)view.getChildrenByName("ExtractSummarized");
		String agg = aggf.getValue();
		writeManualField(DINDENT, "Record Aggregation", agg.equalsIgnoreCase("True") ? "1" : "0", fw, compareMode);

		writeFieldNameValuePairWithOveride(view.getChildrenByName("ExtractFileNumber"), DINDENT,"File Number", fw, compareMode);
		writeFieldNameValuePairWithOveride(view.getChildrenByName("MaxExtractSummaryRecords"), DINDENT,"Buffer Size", fw, compareMode);
		writeFieldNameValuePairWithOveride(view.getChildrenByName("ExtractMaxRecCount"), DINDENT,"Output Limit", fw, compareMode);
		NumericFieldNode wein = (NumericFieldNode) view.getChildrenByName("WriteExitId");
		StringFieldNode wepn = (StringFieldNode) view.getChildrenByName("WriteExitParams");
		if(wein.getValue() != 0) {
			UserExit ex = Repository.getUserExits().get(wein.getValue());
			writeManualField(DINDENT, "User Exit Name", ex.getName(), fw, compareMode);
		} else {
			writeManualField(DINDENT, "User Exit Name", "None", fw, compareMode);
		}
		writeFieldNameValuePairWithOveride(wepn, DINDENT,"User Exit Parameters", fw, compareMode);
	}

	void writeFormatPhase(FieldNodeBase view, Writer fw, boolean compareMode2) throws IOException {
		ContextNode ext = (ContextNode) view.getChildrenByName("Format Phase");
		writeContext(ext, fw);
		ContextNode outfc = (ContextNode) view.getChildrenByName("Output");
		FieldNodeBase outf = outfc.getChildren().get(0);
		writeFieldNameValuePairWithOveride(outf.getChildrenByName("LogicalFilename"), DINDENT,"Output Logical File", fw, compareMode);
		writeFieldNameValuePairWithOveride(outf.getChildrenByName("Name"), DINDENT,"Output Physical File", fw, compareMode);
		//Need to come back to these 
		NumericFieldNode wein = (NumericFieldNode) view.getChildrenByName("FormatExitId");
		StringFieldNode wepn = (StringFieldNode) view.getChildrenByName("FormatExitParams");
		if(wein.getValue() != 0) {
			UserExit ex = Repository.getUserExits().get(wein.getValue());
			writeManualField(DINDENT, "User Exit Name", ex.getName(), fw, compareMode);
		} else {
			writeManualField(DINDENT, "User Exit Name", "None", fw, compareMode);
		}
		writeFieldNameValuePairWithOveride(wepn, DINDENT,"User Exit Parameters", fw, compareMode);
		writeFieldNameValuePairWithOveride(view.getChildrenByName("ExtractMaxRecCount"), DINDENT,"Output Limit", fw, compareMode);
		writeFieldNameValuePairWithOveride(outf.getChildrenByName("FieldDelimiter"), DINDENT,"Field Delimiter", fw, compareMode);
		writeFieldNameValuePairWithOveride(outf.getChildrenByName("TextDelimiter"), DINDENT,"String Delimiter", fw, compareMode);
		writeFieldNameValuePairWithOveride(view.getChildrenByName("GenerateDelimitedHeader"), DINDENT,"Include a header row", fw, compareMode);
		StringFieldNode ffn = (StringFieldNode) view.getChildrenByName("FormatFilter");
		if(ffn != null) {
			writeFieldNameValuePairWithOveride(view.getChildrenByName("FormatFilter"), VDPTextWriter.DINDENT,"Record Filter", fw, compareMode);
		}

	}

	private void writeRecord(FieldNodeBase r, Writer fw) throws IOException {
		int recordType = ((NumericFieldNode)r.getChildrenByName("Record Type")).getValue();
		int recordId = ((NumericFieldNode)r.getChildrenByName("RecordId")).getValue();
		if(recordType == 300 && ignoredLrs.contains(recordId)) {
			r.setState(ComparisonState.RECIGNORE);
		}
		if(recordType == 400) {
			int lrid = ((NumericFieldNode)r.getChildrenByName("LrID")).getValue();
		 	if(ignoredLrs.contains(lrid)) {
				r.setState(ComparisonState.RECIGNORE);
			}
		}
		if(recordType == 1650 || recordType == 651 || recordType == 800) {
			r.setState(ComparisonState.CPPONLY);
		}
		if(cppCompare && recordType == 3000 && recordId > 900000) {
			r.setState(ComparisonState.RECIGNORE);
		}


		switch (recordType) {
			case VDPRecord.VDP_LOGICAL_RECORD:
				fw.write("    "+ ((StringFieldNode)r.getChildrenByName("Name")).getValue()+ ":\n");
				writeFields(r, fw);
				FieldNodeBase fieldsContext = r.getChildrenByName("Fields");
				writeContext(fieldsContext, fw);
				FieldNodeBase ndxContext = r.getChildrenByName("Indexes");
				writeContext(ndxContext, fw);
				break;
			default:
				FieldNodeBase nameNode = r.getChildrenByName("Name");
				if(nameNode != null) {
					fw.write("    "+ ((StringFieldNode)nameNode).getValue()+ ":\n");
				}
				break;
		}
	}

	private void writeFields(FieldNodeBase r, Writer fw) throws IOException {
		Iterator<FieldNodeBase> fi = r.getChildren().iterator();
		while (fi.hasNext()) {
			FieldNodeBase n = (FieldNodeBase) fi.next();
//			preCheckAndChangeRowState(n);
			if(n.getParent().getState() == ComparisonState.RECIGNORE) {
				n.setState(ComparisonState.RECIGNORE);
			}
			if(n.getParent().getState() == ComparisonState.CPPONLY) {
				n.setState(ComparisonState.CPPONLY);
			}
			writeFieldNameValuePair(n, fw, compareMode);
//			writeFieldNameValuePairWithOveride(n, DINDENT,n.getName(), fw, compareMode);
		}
	}

	void writeContext(FieldNodeBase context, Writer fw) throws IOException {
		// if(compareMode) {

		// } else {
			fw.write(String.format("%s\n", ((ContextNode) context).getContexString()));
			Iterator<FieldNodeBase> ci = context.getChildren().iterator();
			while (ci.hasNext()) {
				FieldNodeBase n = (FieldNodeBase) ci.next();
				writeRecord(n, fw);
			}
//		}
	}

	protected  void preCheckAndChangeRowState(FieldNodeBase r) {
		boolean updateRowState = true;
		for( FieldNodeBase n : r.getChildren()) {
			if(n.getFieldNodeType() == FieldNodeType.RECORDPART) {
				preCheckAndChangeRowState(n);
			} else {
				if(n.getState() == ComparisonState.DIFF) {
					if(ignoreTheseDiffs.get(getDiffKey(n)) != null) {
						n.setState(ComparisonState.IGNORED);
					} else if(n.getParent().getParent().getName().equals("Physical_Files")) {
						RecordNode rec =  (RecordNode) n.getParent();
						StringFieldNode ft =  (StringFieldNode) rec.getChildrenByName("FileType");
						if(!ft.equals("DATAB") && n.getName().startsWith("dbms")) {
							n.setState(ComparisonState.IGNORED);
						}
						if(!ft.equals("PIPE") && n.getName().equals("textDelimId")) {
							n.setState(ComparisonState.IGNORED);
						}
						if(!ft.equals("DISK") && n.getName().equals("allocLrecl")) {
							n.setState(ComparisonState.IGNORED);
						}
					} else if(n.getParent().getParent().getName().equals("Columns")) {
						RecordNode rec =  (RecordNode) n.getParent();
						NumericFieldNode v =  (NumericFieldNode) rec.getChildrenByName("viewId");
						if(v !=null &&v.getValue() > 900000  && n.getName().equals("signedInd")) {
							n.setState(ComparisonState.IGNORED);
						}
					} else {
						updateRowState = false;
					}
				}
			}
		}
		if(updateRowState) {
			r.setState(ComparisonState.INSTANCE);
		}
	}
	@Override
	protected String getDiffKey(FieldNodeBase n) {
		return n.getParent().getParent().getName() + "_" + n.getName();
	}

	@Override
	public void setIgnores() {
		//Hide diffs we don't care about via map
		ignoreTheseDiffs.put("Generation_runDate", true); 
		ignoreTheseDiffs.put("Generation_date", true); 
		ignoreTheseDiffs.put("Generation_description", true); 
		ignoreTheseDiffs.put("Generation_time", true); 
		ignoreTheseDiffs.put("Control_Records_description", true); 
		ignoreTheseDiffs.put("Physical_Files_columnId", true); 
		ignoreTheseDiffs.put("Physical_Files_name", true); 
		ignoreTheseDiffs.put("Physical_Files_lfName", true); 
		ignoreTheseDiffs.put("Logical_Records_lrName", true); 
		ignoreTheseDiffs.put("Logical_Records_primaryKey", true); 
		ignoreTheseDiffs.put("LR_Fields_recordId", true); 
		ignoreTheseDiffs.put("LR_Fields_ordinalPosition", true); 
		ignoreTheseDiffs.put("LR_Fields_mask", true); 
		ignoreTheseDiffs.put("Lookup_Paths_columnId", true); 
		ignoreTheseDiffs.put("LR_Indexes_columnId", true); 
		ignoreTheseDiffs.put("LR_Indexes_lrIndexName", true); 
		ignoreTheseDiffs.put("View_Definition_viewName", true); 
		ignoreTheseDiffs.put("View_Definition_ownerUser", true); 
		ignoreTheseDiffs.put("View_Definition_defaultOutputFileId", true); 
		ignoreTheseDiffs.put("View_Definition_columnId", true); 
		ignoreTheseDiffs.put("View_Output_File_name", true); 
		ignoreTheseDiffs.put("View_Output_File_recordDelimId", true); 
		ignoreTheseDiffs.put("View_Output_File_allocRecfm", true); 
		ignoreTheseDiffs.put("View_Output_File_allocLrecl", true); 
		ignoreTheseDiffs.put("View_Output_File_lfName", true); 
		ignoreTheseDiffs.put("View_Output_File_ddnameOutput", true); 
		ignoreTheseDiffs.put("Columns_columnName", true); 
		ignoreTheseDiffs.put("Columns_fieldName", true); 
		ignoreTheseDiffs.put("Column_Sources_sequenceNbr", true); 

		ignoreField.add("RecordId");
		ignoreField.add("Record Length");
		ignoreField.add("RDW Flags");
		ignoreField.add("View ID");
		ignoreField.add("Input File ID");
		ignoreField.add("Column ID");
		ignoreField.add("Record Type");
		ignoreField.add("Sequence Number");
		ignoreField.add("OwnerUser");

		rewrites.put("ViewType", "View Phase");
		rewrites.put("OutputPageSizeMax", "Lines Per Page");
		
	}
}
