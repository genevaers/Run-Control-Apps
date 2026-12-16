package org.genevaers.genevaio.fieldnodes;

/*
 * Copyright Contributors to the GenevaERS Project.
								SPDX-License-Identifier: Apache-2.0 (c) Copyright IBM Corporation
								2008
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


public class ContextNode extends FieldNodeBase{

    private String contexString;

    public ContextNode(String name) {
        setName(name);
        type = FieldNodeBase.FieldNodeType.CONTEXT;
        state = ComparisonState.ORIGINAL;
    }

    public void setContexString(String contexString) {
        this.contexString = contexString;
    }

    public String getContexString() {
        return contexString != null ? contexString : getName();
    }
}
