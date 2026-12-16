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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.genevaers.genevaio.fieldnodes.ComparisonState;
import org.genevaers.genevaio.fieldnodes.ContextNode;
import org.genevaers.genevaio.fieldnodes.FieldNodeBase;
import org.genevaers.genevaio.fieldnodes.MetadataNode;
import org.genevaers.genevaio.fieldnodes.NumericFieldNode;
import org.genevaers.genevaio.fieldnodes.StringFieldNode;
import org.genevaers.utilities.GersFile;

import com.google.common.flogger.FluentLogger;
import com.google.common.flogger.StackSize;

public abstract class TextRecordWriter {
	private static final FluentLogger logger = FluentLogger.forEnclosingClass();
	
	protected Map<String, Boolean> ignoreTheseDiffs = new HashMap<>();
	protected Map<String, String> rewrites = new HashMap<>();
	protected Set<String> ignoreField = new HashSet<>();
	protected int numDiffs;

	public abstract void setIgnores();
	protected abstract String getDiffKey(FieldNodeBase n);
	public abstract void writeDetails( MetadataNode recordsRoot, Writer fw, String generated) throws IOException;

	public void writeFromRecordNodes( MetadataNode recordsRoot, String filename, String generated) {
		logger.atInfo().log("Write report to %s", filename);
		try(Writer fw = new GersFile().getWriter(filename)) {
			writeDetails(recordsRoot, fw, generated);
		} catch (IOException e) {
			logger.atSevere().withCause(e).withStackTrace(StackSize.FULL);
		}
		logger.atInfo().log("Report written for %s", filename);
	}

	protected void writeFieldNameValuePair(FieldNodeBase f, Writer fw, boolean compareMode) throws IOException {
		if(!ignoreField.contains(f.getName())) {
			switch(f.getFieldNodeType()) {
				case FUNCCODE:
					break;
				case METADATA:
					break;
				case CONTEXT:
//				fw.write(String.format("%s\n", ((ContextNode) f).getContexString()));
					break;
				case NOCOMPONENT:
					break;
				case NUMBERFIELD:
					String nname = rewrites.get(f.getName());
					fw.write(String.format("%s    %-20s %s\n", highlightDiff(f, compareMode), nname != null ? nname : f.getName(),((NumericFieldNode) f).getValueString()));
				break;
				case RECORD:
					break;
				case RECORDPART:
					break;
				case ROOT:
					break;
				case STRINGFIELD:
					String name = rewrites.get(f.getName());
					fw.write(String.format("%s    %-20s %s\n", highlightDiff(f, compareMode), name != null ? name : f.getName(),((StringFieldNode) f).getValue( )));
					break;
				case VIEW:
					break;
				default:
					break;

			}
			if(f.getState() == ComparisonState.DIFF) {
				numDiffs++;
			}
		}
	}

	protected void writeFieldNameValuePairWithOveride(FieldNodeBase f, String indent, String override, Writer fw, boolean compareMode) throws IOException {
			if(compareMode) {
				if(f.getState() == ComparisonState.DIFF) {
					numDiffs++;
					switch(f.getFieldNodeType()) {
						case NUMBERFIELD:
							NumericFieldNode nf = (NumericFieldNode) f;
							fw.write(String.format("%sVDPOLD: %-20s %d\n", indent, override, nf.getDiffValue()));
							fw.write(String.format("%sVDPNEW: %-20s %d\n", indent, override, nf.getValue()));
							//fw.write(String.format("%s    %-20s %s\n", highlightDiff(f, compareMode), override,((NumericFieldNode) f).getValueString()));
						break;
						case STRINGFIELD:
							fw.write(String.format("%sVDPOLD: %-20s %s\n", indent, override,((StringFieldNode) f).getDiffValue( )));
							fw.write(String.format("%sVDPNEW: %-20s %s\n", indent, override,((StringFieldNode) f).getValue()));
							break;
						default:
							break;
					}
				}
			} else {
				switch(f.getFieldNodeType()) {
					case NUMBERFIELD:
						fw.write(String.format("%s%-20s %s\n", indent, override,((NumericFieldNode) f).getValueString()));
						//fw.write(String.format("%s    %-20s %s\n", highlightDiff(f, compareMode), override,((NumericFieldNode) f).getValueString()));
					break;
					case STRINGFIELD:
						fw.write(String.format("%s%-20s %s\n", indent, override,((StringFieldNode) f).getValue( )));
	//					fw.write(String.format("%s    %-20s %s\n", highlightDiff(f, compareMode), override,((StringFieldNode) f).getValue( )));
						break;
					default:
						break;

				}
			}
	}

	protected void writeManualField(String indent, String name, String value, Writer fw, boolean compareMode) throws IOException {
			fw.write(String.format("%s%-20s %s\n", indent, name, value));
	}

	protected void writeManualFieldDiff(String indent, String name, String value, String diff, Writer fw) throws IOException {
			fw.write(String.format("%s%-20s\n", indent, name));
			fw.write(String.format("%s%-21s VDPOLD: %s\n", indent, name, value));
			fw.write(String.format("%s%-21s VDPNEW: %s\n", indent, name, diff));
	}

	protected void writeSubheading(String h, Writer fw) throws IOException {
		fw.write(String.format("  %s\n", h));
	}

	private String highlightDiff(FieldNodeBase f, boolean compareMode) {
		String retval = "       ";
		switch(f.getState()) {
			case DIFF:
			retval = "***    ";
			break;
			case ORIGINAL:
			if(compareMode) {
				retval = "New    ";
			}
			break;
			case NEW:
			retval = "Old    ";
			break;
			case CHANGED:
				break;
			case IGNORED:
				//retval = "Ignored";
				retval = "***    ";
				break;
			case RECIGNORE:
				return "RCGOnly";
			case CPPONLY:
				return "CPPOnly";
			case INSTANCE:
				break;
			case MAPPED:
				return "Mapped ";
			default:
				break;
		}
		return retval;
	}

	public int getNumDiffs() {
		return numDiffs;
	}

	public boolean diffsFound() {
		return numDiffs > 0;
	}

}
