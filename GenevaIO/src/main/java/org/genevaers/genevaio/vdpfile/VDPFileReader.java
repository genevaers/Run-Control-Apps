package org.genevaers.genevaio.vdpfile;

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

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.google.common.flogger.FluentLogger;
import com.google.common.flogger.StackSize;

import org.genevaers.genevaio.fieldnodes.ContextNode;
import org.genevaers.genevaio.fieldnodes.FieldNodeBase;
import org.genevaers.genevaio.fieldnodes.MetadataNode;
import org.genevaers.genevaio.fieldnodes.NoComponentNode;
import org.genevaers.genevaio.fieldnodes.NumericFieldNode;
import org.genevaers.genevaio.fieldnodes.RecordNode;
import org.genevaers.genevaio.fieldnodes.RootTypeFactory;
import org.genevaers.genevaio.fieldnodes.StringFieldNode;
import org.genevaers.genevaio.fieldnodes.ViewFieldNode;
import org.genevaers.genevaio.recordreader.FileRecord;
import org.genevaers.genevaio.recordreader.RecordFileReader;
import org.genevaers.genevaio.recordreader.RecordFileReaderWriter;
import org.genevaers.genevaio.vdpfile.record.VDPRecord;
import org.genevaers.repository.Repository;
import org.genevaers.repository.calculationstack.CalcStack;
import org.genevaers.repository.components.ControlRecord;
import org.genevaers.repository.components.LRField;
import org.genevaers.repository.components.LRIndex;
import org.genevaers.repository.components.LogicalRecord;
import org.genevaers.repository.components.LookupPathKey;
import org.genevaers.repository.components.PhysicalFile;
import org.genevaers.repository.components.ReportFooter;
import org.genevaers.repository.components.ReportHeader;
import org.genevaers.repository.components.UserExit;
import org.genevaers.repository.components.ViewColumn;
import org.genevaers.repository.components.ViewColumnSource;
import org.genevaers.repository.components.ViewDefinition;
import org.genevaers.repository.components.ViewNode;
import org.genevaers.repository.components.ViewSortKey;
import org.genevaers.repository.components.ViewSource;
import org.genevaers.repository.components.enums.JustifyId;
import org.genevaers.utilities.GersConfigration;
import org.jspecify.annotations.NonNull;

public class VDPFileReader{
    private static final FluentLogger logger = FluentLogger.forEnclosingClass();

	private boolean writeCSV;
	private MetadataNode recordsRoot;
	private boolean compare;
	
	private File vdpFile;
	private RecordFileReader rr;
	private int numrecords;

	private ViewNode currentView;

	private VDPFileRecordReader recordReader = new VDPFileRecordReader();

	private Path filePath;

	private Set<String> csvHeaderWritten = new HashSet<String>();

	private VDPManagementRecords vdpManagementRecords = new VDPManagementRecords();

	private ViewManagementData currentVMD;
	private int currentViewID;

	private short currentType;

	private RecordNode currentTypeRoot;
	private int currentLRID;
	private int currentLookupID;
	private int currentLKStep;

	private ContextNode lrContext; 
	private FieldNodeBase lrsroot;
	private RecordNode currentLR_Record;
	private MetadataNode currentLRFields;

	private RecordNode currentViewNode;
	private ViewFieldNode currentColumnNode;

	private static Map<Integer, FieldNodeBase> lrNodes = new TreeMap<>();
	private static Map<Integer, FieldNodeBase> viewNodes = new TreeMap<>();
	private static Map<Integer, FieldNodeBase> columnNodes = new TreeMap<>();
	private static Map<Integer, FieldNodeBase> columnSourceNodes = new TreeMap<>();
	private static Map<Integer, FieldNodeBase> lookupNodes = new TreeMap<>();

	private ContextNode pfContext;

	private FieldNodeBase currentlk;
	private FieldNodeBase lkStepsContext;
	private FieldNodeBase lkStepContext;

	private ContextNode vwContext;

	private FieldNodeBase lookupsContext;

	private FieldNodeBase stepSources;


	
	public VDPFileReader() {}

	public void addToRepsitory() {
		try {
			readVDP();
		} catch (Exception e) {
			logger.atSevere().withCause(e).withStackTrace(StackSize.FULL);
		}
	}

	public void setRecordsRoot(MetadataNode recordsRoot2) {
		this.recordsRoot = recordsRoot2;
	}

	public void setCompare(boolean comp) {
		this.compare = comp;
	}

	public void open(Path vdpPath, String name) {
			vdpFile = vdpPath.toFile();
	}
	
	private void readVDP() throws Exception {
		rr = RecordFileReaderWriter.getReader();
		rr.readRecordsFrom(vdpFile);
		FileRecord rec = rr.readRecord();
		while (rr.isAtFileEnd() == false) {
			numrecords++;
			addVDPRecordToRepo(rec);
			rec.bytes.clear();
			rec = rr.readRecord();
		}
		//addVDPRecordToRepo(rec);
		logger.atInfo().log("Read %d VDP records", numrecords);
		rr.close();
	}

	private void addVDPRecordToRepo(FileRecord rec) throws Exception{
		VDPFileObject vdpObject = null;
		rec.dump();
		int viewID = rec.bytes.getInt(2);
		short recType = rec.bytes.getShort(14);
		logger.atFine().log("RecType %d", recType);
		rec.bytes.rewind();
		switch(recType) {
		case VDPRecord.VDP_GENERATION:
			vdpObject = makeAndStoreGenerationRecord(recordReader, rec);
			break;
		case VDPRecord.VDP_FORMAT_VIEWS:
			vdpObject = makeAndStoreFormatViewsRecord(recordReader, rec);
			break;
		case VDPRecord.VDP_CONTROL:
			vdpObject = makeAndStoreControlRecord(recordReader, rec);
			break;
		case VDPRecord.VDP_PHYSICAL_FILE:
			vdpObject = makeAndStorePhysicalFileRecord(recordReader, rec);
			break;
		case VDPRecord.VDP_EXIT:
			vdpObject = makeAndStoreUserExitRoutine(recordReader, rec);
			break;
		case VDPRecord.VDP_LOGICAL_RECORD:
			vdpObject = makeAndStoreLogicalRecord(recordReader, rec);
			break;
		case VDPRecord.VDP_LRFIELD:
			vdpObject = makeAndStoreLRFieldRecord(recordReader, rec);
			break;
		case VDPRecord.VDP_INDEX:
			vdpObject = makeAndStoreIndexRecord(recordReader, rec);
			break;
		case VDPRecord.VDP_LOOKUP:
		case VDPRecord.VDP_LOOKUP_OLD:
			vdpObject = makeAndStoreLookupPathRecord(recordReader, rec);
			break;
		case VDPRecord.VDP_LOOKUP_TARGET_SET:
			vdpObject = makeAndStoreLookupTargetSet(recordReader, rec);
			break;
		case VDPRecord.VDP_LOOKUP_GENMAP:
			vdpObject = makeAndStoreLookupGenerationMap(recordReader, rec);
			break;
		case VDPRecord.VDP_EXTRACT_OUTPUT_FILE:
			vdpObject = makeAndStoreExtractOutputFile(recordReader, rec);
			break;
		case VDPRecord.VDP_EXTRACT_RECORD_FILE:
			vdpObject = makeAndStoreExtractRecordFile(recordReader, rec);
			break;
		case VDPRecord.VDP_VIEW:
			vdpObject = makeAndStoreView(recordReader, rec);
			break;
		case VDPRecord.VDP_FORMAT_OUTPUT_FILE:
			vdpObject = makeAndStoreFormatOutputFile(recordReader, rec);
			break;
		case VDPRecord.VDP_EXTRACT_TARGET_SET:
			vdpObject = makeAndStoreExtractTargetSet(recordReader, rec);
			break;
		case VDPRecord.VDP_COLUMN:
			vdpObject = makeAndStoreViewColumn(recordReader, rec);
			break;
		case VDPRecord.VDP_SORT_KEY:
			vdpObject = makeAndStoreViewSortKey(recordReader, rec);
			break;
		case VDPRecord.VDP_VIEW_SOURCE:
			vdpObject = makeAndStoreViewSource(recordReader, rec);
			break;
		case VDPRecord.VDP_EXTRACT_FILTER:
			vdpObject = makeAndStoreExtractFilter(recordReader, rec);
			break;
		case VDPRecord.VDP_COLUMN_SOURCE:
			vdpObject = makeAndStoreViewColumnSource(recordReader, rec);
			break;
		case VDPRecord.VDP_COLUMN_LOGIC:
			vdpObject = makeAndStoreViewColumnLogicText(recordReader, rec);
			break;
		case VDPRecord.VDP_OUTPUT_LOGIC:
			vdpObject = makeAndStoreViewOutputLogic(recordReader, rec);
			break;
		case VDPRecord.VDP_FORMAT_FILTER_LOGIC:
			vdpObject = makeAndStoreFormatFilterLogic(recordReader, rec);
			break;
		case VDPRecord.VDP_COLUMN_CALCULATION:
			vdpObject = makeAndStoreColumnCalculation(recordReader, rec);
			break;
		case VDPRecord.VDP_FORMAT_FILTER_STACK:
			vdpObject = makeAndStoreFormatStack(recordReader, rec);
			break;
		case VDPRecord.VDP_COLUMN_CALCULATION_LT:
			vdpObject = makeAndStoreColumnCalculationStack(recordReader, rec);			
			break;
		case VDPRecord.VDP_HEADER:
			vdpObject = makeAndStoreReportHeader(recordReader, rec);			
			break;
		case VDPRecord.VDP_FOOTER:
			vdpObject = makeAndStoreReportFooter(recordReader, rec);			
			break;

		case VDPRecord.VDP_FORMAT_FILTER_OLD:
		case VDPRecord.VDP_COLUMN_CALCULATION_OLD:
		case VDPRecord.VDP_EXTRACT_FILTER_OLD:
		case VDPRecord.VDP_COLUMN_LOGIC_OLD:
		case VDPRecord.VDP_COLUMN_LOGIC_LT:
		default:
			logger.atWarning().log("Rec Num " + numrecords + " Ignoring type" + recType);
		}
		buildTreeIfNeeded(recType, vdpObject, viewID);
	}

	//For the comparision report we need to organise the record trees as children of their parents
	//View has view Columns, has view column sources etc
	//Will make for a more readable report anyway
	//
	//Remembering the C++ way of doing this we will need different node types.
	//Headers and sub headers - Those that are printed in the report to provide context of a difference
	//We could just add a context flag to each node? Name nodes and record ID nodes... 
	private void buildTreeIfNeeded(short recType, VDPFileObject vdpObject, int viewID) {
		if(recordsRoot != null) {
			if(currentType != recType) {
				currentType = recType;
			// 	if(viewID > 0) {
			// 		currentViewNode = checkAndGetViewNode(viewID);
			// 		currentTypeRoot = RootTypeFactory.getRecordNodeForType(recType);
			// 		currentTypeRoot = (RecordNode) currentViewNode.add(currentTypeRoot, compare);
			// 	} else {
					currentTypeRoot = RootTypeFactory.getRecordNodeForType(recType);
			// 		currentTypeRoot = (RecordNode) recordsRoot.add(currentTypeRoot, compare);
			// 	}
			}
			buildVDPHeirachy(vdpObject);
		}
		
	}

	private boolean buildVDPHeirachy(VDPFileObject vdpObject) {
		boolean added = false;
		switch (currentType) {
			case VDPRecord.VDP_GENERATION:
				ContextNode generationContext = new ContextNode("Generation Details"); 
				FieldNodeBase genroot = recordsRoot.add(generationContext, compare);
				vdpObject.addRecordNodes(genroot, compare);
				added = true;
				break;
			case VDPRecord.VDP_FORMAT_VIEWS:
				ContextNode fvs = new ContextNode("Format Views");
				recordsRoot.add(fvs, compare);
				vdpObject.addRecordNodes(fvs, compare);
				added = true;
				break;
			case VDPRecord.VDP_CONTROL:
				ContextNode controlContext = new ContextNode("Control Records"); 
				FieldNodeBase ctrlroot = recordsRoot.add(controlContext, compare);
				vdpObject.addRecordNodes(ctrlroot, compare);
				break;
			case VDPRecord.VDP_PHYSICAL_FILE:
				//Need to come back and juggle the LFs view
				if(pfContext == null) {
					pfContext = new ContextNode("Physical Files"); 
				}
				FieldNodeBase pfroot = recordsRoot.add(pfContext, compare);
				vdpObject.addRecordNodes(pfroot, compare);
				break;
			case VDPRecord.VDP_LOGICAL_RECORD:
				if(lrContext == null) {
					lrContext = new ContextNode("Logical Records"); 
					lrsroot = recordsRoot.add(lrContext, compare);
				}
				VDPLogicalRecord lr = (VDPLogicalRecord)vdpObject;
				vdpObject.addRecordNodes(lrsroot, compare);
				lrNodes.putIfAbsent(lr.getRecordId(), lrsroot.getChildren().getLast());
				FieldNodeBase lrRecNode = lrsroot.getChildren().getLast();
				ContextNode fieldsContext = new ContextNode("Fields");
				fieldsContext.setContexString("LR Fields");			
				lrRecNode.add(fieldsContext, compare);
				ContextNode indexesContext = new ContextNode("Indexes");
				indexesContext.setContexString("Index Fields");			
				lrRecNode.add(indexesContext, compare);
				break;
            case VDPRecord.VDP_LRFIELD: {
					VDPLRField lrf = (VDPLRField)vdpObject;
					if(currentLRID != lrf.getLrId()) {
						currentLR_Record = (RecordNode) lrNodes.get(lrf.getLrId());
					}
					ContextNode lrfieldsContext = (ContextNode) currentLR_Record.getChildrenByName("Fields");
					vdpObject.addRecordNodes(lrfieldsContext, compare);
				}
				break;
			case VDPRecord.VDP_INDEX:
				VDPLRIndex lri = (VDPLRIndex)vdpObject;
				if(currentLRID != lri.getLrId()) {
					currentLR_Record = (RecordNode) lrNodes.get(lri.getLrId());
				}
				ContextNode lrIndexContext = (ContextNode) currentLR_Record.getChildrenByName("Indexes");
				vdpObject.addRecordNodes(lrIndexContext, compare);
				break;
			case VDPRecord.VDP_LOOKUP:
				if(lookupsContext == null) {
					lookupsContext = new ContextNode("Lookups"); 
				}
				lookupsContext = recordsRoot.add(lookupsContext, compare);
				VDPLookupPathKey lkKey = (VDPLookupPathKey) vdpObject;
				//Add Lookup
				//Add Step
				//Add key to step
				int lkId = lkKey.getRecordId();
				if(currentLookupID != lkId) {
					currentLookupID = lkId;
					currentlk = lookupNodes.computeIfAbsent(lkId, lk -> makeLookupNode(lkId));
					currentlk.add(new StringFieldNode("Name", lkKey.getJoinName()), compare);
					currentlk.add(new NumericFieldNode("RecordId", lkKey.getRecordId()), compare);
					currentlk.add(new NumericFieldNode("Record Type", lkKey.getRecordType()), compare);
					// lkContext.add(new NumericFieldNode("Target LR ID", lkKey.getTargetLrId()), compare);
					// lkContext.add(new NumericFieldNode("Target LF ID", lkKey.getInputFileId()), compare);
					lkStepsContext = currentlk.getChildrenByName("Steps");
					lookupsContext.add(currentlk, compare);
				}
				if(lkKey.getStepNbr() != currentLKStep) {
					//if we're in compae mode the currect step should alread exist
					//we need to make the currentlkStep the one matching the record 
					String stepName =String.format("Step %d", lkKey.getStepNbr());
					//lkStepsContext.computeIfAbsent(lkId, lk -> makeLookupNode(lkId));
					lkStepContext = new ContextNode(stepName);
					lkStepContext = lkStepsContext.add(lkStepContext, compare);
					lkStepContext.add(new NumericFieldNode("Target LR ID", lkKey.getTargetLrId()), compare);
					lkStepContext.add(new NumericFieldNode("Target LF ID", lkKey.getInputFileId()), compare);
					stepSources = new ContextNode("Sources");
					stepSources = lkStepContext.add(stepSources, compare);
					currentLKStep = lkKey.getStepNbr();
				}
				FieldNodeBase keyContext = new ContextNode(String.format("Source %d", lkKey.getSequenceNbr()));
				keyContext = stepSources.add(keyContext, compare);
				vdpObject.addRecordNodes(keyContext, compare);
				break;
			case VDPRecord.VDP_VIEW:{
				if(vwContext == null) {
					vwContext = new ContextNode("Views"); 
				}
				FieldNodeBase vwroot = recordsRoot.add(vwContext, compare);
				vdpObject.addRecordNodes(vwroot, compare);
				FieldNodeBase viewNode = vwroot.getChildren().getLast();

				VDPViewDefinition vw = (VDPViewDefinition)vdpObject;
				viewNodes.putIfAbsent(vw.getRecordId(), viewNode);
				
				ContextNode extractContext = new ContextNode("Extract Phase");
				viewNode.add(extractContext, compare);
				ContextNode formatContext = new ContextNode("Format Phase");
				viewNode.add(formatContext, compare);
				ContextNode columnsContext = new ContextNode("Columns");
				columnsContext.setContexString("View Columns");			
				viewNode.add(columnsContext, compare);
				ContextNode sourcesContext = new ContextNode("Sources");
				sourcesContext.setContexString("View Sources");			
				viewNode.add(sourcesContext, compare);
				ContextNode outputContext = new ContextNode("Output");
				viewNode.add(outputContext, compare);
				}
				break;
			case VDPRecord.VDP_COLUMN:{
					VDPViewColumn vc = (VDPViewColumn)vdpObject;
					if(currentViewID != vc.getViewId()) {
						currentViewNode = (RecordNode) viewNodes.get(vc.getViewId());
					}
					ContextNode columnsContext = (ContextNode) currentViewNode.getChildrenByName("Columns");
					vdpObject.addRecordNodes(columnsContext, compare);
					FieldNodeBase cn = columnsContext.getChildren().getLast();
					FieldNodeBase oldcn = columnNodes.putIfAbsent(vc.getRecordId(), cn);
					if(oldcn != null) {
						cn = oldcn;
					}
					columnsContext.add(cn, compare);
					ContextNode columnSourcesContext = new ContextNode("ColumnSources");
					columnSourcesContext.setContexString("Column Sources");			
					cn.add(columnSourcesContext, compare);
					ContextNode sortkeyContext = new ContextNode("SortKey");
					sortkeyContext.setContexString("Sort Key Properties");			
					cn.add(sortkeyContext, compare);
				}
				break;
			case VDPRecord.VDP_VIEW_SOURCE: {
					VDPViewSource vs = (VDPViewSource)vdpObject;
					if(currentViewID != vs.getViewId()) {
						currentViewNode = (RecordNode) viewNodes.get(vs.getViewId());
					}
					ContextNode sourcesContext = (ContextNode) currentViewNode.getChildrenByName("Sources");
					vdpObject.addRecordNodes(sourcesContext, compare);
				}
			break;
			case VDPRecord.VDP_COLUMN_SOURCE: {
					VDPViewColumnSource vcs = (VDPViewColumnSource)vdpObject;
					FieldNodeBase cn = columnNodes.get(vcs.getColumnId());
					ContextNode columnSourceContext = (ContextNode) cn.getChildrenByName("ColumnSources");
					vdpObject.addRecordNodes(columnSourceContext, compare);
					columnSourceNodes.putIfAbsent(vcs.getRecordId(), columnSourceContext.getChildren().getLast());
					}
				break;
			case VDPRecord.VDP_FORMAT_OUTPUT_FILE:
					VDPFormatFile vf = (VDPFormatFile)vdpObject;
					if(currentViewID != vf.getViewId()) {
						currentViewNode = (RecordNode) viewNodes.get(vf.getViewId());
					}
					ContextNode vfo = (ContextNode) currentViewNode.getChildrenByName("Output");
					vdpObject.addRecordNodes(vfo, compare);
					break;
			case VDPRecord.VDP_SORT_KEY: {
					VDPViewSortKey vsk = (VDPViewSortKey)vdpObject;
					FieldNodeBase cn = columnNodes.get(vsk.getColumnId());
					ContextNode skContext = (ContextNode) cn.getChildrenByName("SortKey");
					vdpObject.addRecordNodes(skContext, compare);
				}
				break;
			case VDPRecord.VDP_COLUMN_CALCULATION: {
				VDPColumnCalculationLogic ccr = (VDPColumnCalculationLogic) vdpObject;
				FieldNodeBase cn = columnNodes.get(ccr.getColumnId());
				StringFieldNode calc = new StringFieldNode("Calculation", ccr.getLogic());
				cn.add(calc, compare);
			    }
				break;

			case VDPRecord.VDP_COLUMN_LOGIC: {
				VDPColumnLogic clr = (VDPColumnLogic) vdpObject;
				StringFieldNode logic = new StringFieldNode("LogicText", "\n" +clr.getLogic());
				//Don't add to the column
				//Add to the correct viewcolumn source
				//We need to find it ... 
				FieldNodeBase vcsn = columnSourceNodes.get(clr.getRecordId());
				if(vcsn != null) {
					vcsn.add(logic, compare);
				}
				}
				break;
			case VDPRecord.VDP_FORMAT_FILTER_LOGIC: {
					VDPFormatFilterLogic ffr = (VDPFormatFilterLogic) vdpObject;
					StringFieldNode logic = new StringFieldNode("FormatFilter", ffr.getLogic());
					if(currentViewID != ffr.getViewId()) {
						currentViewNode = (RecordNode) viewNodes.get(ffr.getViewId());
					}
					currentViewNode.add(logic, compare);
				}
				break;

			default:
//				currentTypeRoot = RootTypeFactory.getRecordNodeForType(currentType);
				// vdpObject.addRecordNodes(currentTypeRoot, compare);		
				// recordsRoot.add(currentTypeRoot, compare);		
				break;
		}
		return added;
	}

	private FieldNodeBase makeLookupNode(int lkId) {
		FieldNodeBase lkn = new ContextNode("Lookup_" + lkId);
		lkn.add(new ContextNode("Steps"), compare);
		return lkn;
	}

	private VDPFileObject makeAndStoreReportHeader(VDPFileRecordReader recordReader, FileRecord rec) throws Exception {
		VDPHeader vh =  new VDPHeader();
		vh.readRecord(recordReader, rec);
		ReportHeader rh = new ReportHeader();
		if(vh.getJustification() == null) {
			vh.setJustification(JustifyId.NONE);
		}
		vh.populateComponent(rh);
		currentView.addReportHeader(rh);
		return vh;
	}

	private VDPFileObject makeAndStoreReportFooter(VDPFileRecordReader recordReader, FileRecord rec) throws Exception {
		VDPFooter vf =  new VDPFooter();
		vf.readRecord(recordReader, rec);
		ReportFooter rf = new ReportFooter();
		if(vf.getJustification() == null) {
			vf.setJustification(JustifyId.NONE);
		}
		vf.populateComponent(rf);
		currentView.addReportFooter(rf);
		return vf;
	}

	private VDPFileObject makeAndStoreColumnCalculationStack(VDPFileRecordReader recordReader2, FileRecord rec) throws Exception {
		VDPColumnCalculationStack ccs = new VDPColumnCalculationStack();
		ccs.readRecord(recordReader, rec);
		ByteBuffer bb = ByteBuffer.allocate(ccs.getStack().size());
		for(int i=0; i<ccs.getStack().size(); i++ ) {
			bb.put(ccs.getStack().get(i));
		}
		ViewColumn col = currentView.getColumnByID(ccs.getColumnId());
		CalcStack cs = new CalcStack(bb, 0, 0);
		cs.buildEntriesArrayFromTheBuffer();
		col.setColumnCalculationStack(cs);
		return ccs;
	}

	private VDPFileObject makeAndStoreFormatStack(VDPFileRecordReader recordReader, FileRecord rec) throws Exception {
		VDPFormatFilterStack ffs = new VDPFormatFilterStack();
		ffs.readRecord(recordReader, rec);
		ByteBuffer bb = ByteBuffer.allocate(ffs.getStack().size());
		for(int i=0; i<ffs.getStack().size(); i++ ) {
			bb.put(ffs.getStack().get(i));
		}
		CalcStack cs = new CalcStack(bb, 0, 0);
		cs.buildEntriesArrayFromTheBuffer();
		currentView.setCalcStack(cs);
		return ffs;
	}

	private VDPColumnCalculationLogic makeAndStoreColumnCalculation(VDPFileRecordReader recordReader, FileRecord rec) throws Exception {
		VDPColumnCalculationLogic ccr = new VDPColumnCalculationLogic();
		ccr.readRecord(recordReader, rec);
		//Should we hold onto the current view as a convenience/optimisation?
		//Should that be done in the repository?
		//Should we find the view each time (do that within the repository?)
		ViewColumn col = currentView.getColumnByID(ccr.getColumnId());
		col.setColumnCalculation(ccr.getLogic());
		return ccr;
	}

	private VDPFormatFilterLogic makeAndStoreFormatFilterLogic(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPFormatFilterLogic ffr = new VDPFormatFilterLogic();
		ffr.readRecord(recordReader, rec);
		currentView.setFormatFilterLogic(ffr.getLogic());
		return ffr;
	}

	private VDPExtractOutputLogic makeAndStoreViewOutputLogic(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPExtractOutputLogic eol = new VDPExtractOutputLogic();
		 eol.readRecord(recordReader, rec);
		ViewSource vs = currentView.getViewSourceById(eol.getRecordId());
		vs.setExtractOutputLogic(eol.getLogic());
		return eol;
	}

	private VDPColumnLogic makeAndStoreViewColumnLogicText(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPColumnLogic vcl = new VDPColumnLogic();
		vcl.readRecord(recordReader, rec);
		ViewColumn vc = currentView.getColumnNumber(vcl.getColumnId());
		ViewColumnSource vcs = vc.findFromSourcesByID(vcl.getRecordId());
		vcs.setLogicText(vcl.getLogic());
		return vcl;
	}

	private VDPViewColumnSource makeAndStoreViewColumnSource(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPViewColumnSource vvcs = new VDPViewColumnSource();
		vvcs.readRecord(recordReader, rec);
		ViewColumnSource vcs = new ViewColumnSource();
		vvcs.populateComponent(vcs);
		currentView.addViewColumnSource(vcs);
		return vvcs;
	}

	private VDPExtractFilter makeAndStoreExtractFilter(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPExtractFilter ef = new VDPExtractFilter();
		ef.readRecord(recordReader, rec);
		ViewSource vs = currentView.getViewSourceById(ef.getRecordId());
		vs.setExtractFilter(ef.getLogic());
		return ef;
	}

	private VDPViewSource makeAndStoreViewSource(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPViewSource vsr = new VDPViewSource();
		vsr.readRecord(recordReader, rec);
		ViewSource vs = new ViewSource();
		vsr.populateComponent(vs);
		currentView.addViewSource(vs);
		return vsr;
	}

	private VDPViewSortKey makeAndStoreViewSortKey(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPViewSortKey vvsk = new VDPViewSortKey();
		vvsk.readRecord(recordReader, rec);
		ViewSortKey vsk = new ViewSortKey();
		vvsk.populateComponent(vsk);
		currentView.addViewSortKey(vsk);
		return vvsk;
	}

	private VDPViewColumn makeAndStoreViewColumn(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPViewColumn vvc = new VDPViewColumn();
		vvc.readRecord(recordReader, rec);
		ViewColumn vc = new ViewColumn();
		vvc.populateComponent(vc);
		currentView.addViewColumn(vc);
		return vvc;
	}

	private VDPExtractTargetSet makeAndStoreExtractTargetSet(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPExtractTargetSet ets = new VDPExtractTargetSet();
		ets.readRecord(recordReader, rec);
		currentVMD.setExtractTargetSet(ets);
		return ets;
	}

	private VDPFormatFile makeAndStoreFormatOutputFile(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPFormatFile vffr = new VDPFormatFile();
		vffr.readRecord(recordReader, rec);
		currentVMD.setFormatFile(vffr);
		// Populate the ViewNode's OutputFile from the VDP record
		if (currentView != null) {
			vffr.populateComponent(currentView.getOutputFile());
		}
		return vffr;
	}

	private VDPViewDefinition makeAndStoreView(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPViewDefinition vvd = new VDPViewDefinition();
		vvd.readRecord(recordReader, rec);
		ViewDefinition vd = new ViewDefinition();
		vvd.populateComponent(vd);
		currentView = Repository.getViewNodeMakeIfDoesNotExist(vd);
		currentVMD = vdpManagementRecords.getViewManagmentData(currentView.getID());
		return vvd;
	}

	private VDPExtractRecordFile makeAndStoreExtractRecordFile(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPExtractRecordFile ver = new VDPExtractRecordFile();
		ver.readRecord(recordReader, rec);
		vdpManagementRecords.setExtractRecordFile(ver);
		return ver;
	}

	private VDPExtractFile makeAndStoreExtractOutputFile(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPExtractFile vef = new VDPExtractFile();
		vef.readRecord(recordReader, rec);
		vdpManagementRecords.setExtractOutpuFile(vef);
		return vef;
	}

	private VDPLookupGenMap makeAndStoreLookupGenerationMap(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPLookupGenMap lgm = new VDPLookupGenMap();
		lgm.readRecord(recordReader, rec);
		vdpManagementRecords.setLookupPathGenerationMap(lgm);
		return lgm;
	}

	private VDPLookupPathTargetSet makeAndStoreLookupTargetSet(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPLookupPathTargetSet vlpts = new VDPLookupPathTargetSet();
		vlpts.readRecord(recordReader, rec);	
		vdpManagementRecords.setLookupPathTargetSet(vlpts);
		return vlpts;
	}

	private VDPLookupPathKey makeAndStoreLookupPathRecord(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPLookupPathKey vlpk = new VDPLookupPathKey();
		vlpk.readRecord(recordReader, rec);
		LookupPathKey lpk = new LookupPathKey();
		vlpk.populateComponent(lpk);
		Repository.addLookupPathKey(lpk);
		return vlpk;
	}

	private VDPLRIndex makeAndStoreIndexRecord(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPLRIndex vndx = new VDPLRIndex();
		vndx.readRecord(recordReader, rec);
		LRIndex lri = new LRIndex();
		vndx.populateComponent(lri);
		Repository.addLRIndex(lri);
		return vndx;
	}

	private VDPLRField makeAndStoreLRFieldRecord(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPLRField vlrf = new VDPLRField();
		vlrf.readRecord(recordReader, rec);
		LRField lrf = new LRField();
		vlrf.populateComponent(lrf);
		Repository.addLRField(lrf);
		return vlrf;
	}

	private VDPLogicalRecord makeAndStoreLogicalRecord(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPLogicalRecord vlr = new VDPLogicalRecord();
		vlr.readRecord(recordReader, rec);
		LogicalRecord lr = new LogicalRecord();
		vlr.populateComponent(lr);
		Repository.addLogicalRecord(lr);
		return vlr;
	}

	private VDPExit makeAndStoreUserExitRoutine(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPExit ve = new VDPExit();
		ve.readRecord(recordReader, rec);
		UserExit ue = new UserExit();
		ve.populateComponent(ue);
		Repository.getUserExits().add(ue, ue.getComponentId(), ue.getName());
		return ve;
	}

	private VDPPhysicalFile makeAndStorePhysicalFileRecord(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPPhysicalFile vpf = new VDPPhysicalFile();
		vpf.readRecord(recordReader, rec);
		PhysicalFile pf = new PhysicalFile();
		vpf.populateComponent(pf);
		Repository.addPhysicalFile(pf);
		return vpf;
	}

	private VDPControlRecord makeAndStoreControlRecord(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		VDPControlRecord vcr = new VDPControlRecord();
		vcr.readRecord(recordReader, rec);
		ControlRecord cr = new ControlRecord();
		vcr.populateComponent(cr);
		Repository.getControlRecords().add(cr, cr.getComponentId(), cr.getName());
		return vcr;
	}

	private VDPFormatViews makeAndStoreFormatViewsRecord(VDPFileRecordReader recordReader, FileRecord rec
			) throws Exception {
		VDPFormatViews vfviews = new VDPFormatViews();
		vfviews.readRecord(recordReader, rec);
		vdpManagementRecords.setFormatViews(vfviews);
		return vfviews;
	}

	private VDPGenerationRecord makeAndStoreGenerationRecord(VDPFileRecordReader recordReader, FileRecord rec )
			throws Exception {
		//Look ahead to get the text format
		if(rec.bytes.get(39) == 1) {
			VDPFileRecordReader.setASCIIText();
		} else {
			VDPFileRecordReader.setEBCDICText();
		}
		logger.atInfo().log("Text is %s", VDPFileRecordReader.isASCIItext() ? "ASCII" : "EBCDIC");
		VDPGenerationRecord vgen = new VDPGenerationRecord();
		vgen.readRecord(recordReader, rec);
		vdpManagementRecords.setViewGeneration(vgen);
		logger.atInfo().log("gen from %s", vgen.getDescription());
		return vgen;
	}

	public int numRecordsRead() {
		return numrecords;
	}
	
	public void close() throws IOException {
		rr.close();		
	}

	public boolean isWriteCSV() {
		return writeCSV;
	}

	public void setWriteCSV(boolean writeCSV) {
		this.writeCSV = writeCSV;
	}

	public VDPManagementRecords getViewManagementRecords() {
		return vdpManagementRecords;
	}

}
