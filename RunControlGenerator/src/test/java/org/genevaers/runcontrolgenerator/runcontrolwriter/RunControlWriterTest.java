package org.genevaers.runcontrolgenerator.runcontrolwriter;

/*
 * Copyright Contributors to the GenevaERS Project. SPDX-License-Identifier: Apache-2.0 (c) Copyright IBM Corporation 2008.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import org.genevaers.genevaio.vdpfile.VDPGenerationRecord;
import org.junit.jupiter.api.Test;

class RunControlWriterTest {

    @Test
    void generationTimestampUsesCalendarYearAtYearBoundary() {
        Locale previousLocale = Locale.getDefault(Locale.Category.FORMAT);
        TimeZone previousTimeZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            for (Locale locale : new Locale[] {Locale.US, Locale.UK}) {
                Locale.setDefault(Locale.Category.FORMAT, locale);

                // The reported December dates belong to week 1 of 2027.
                assertTimestamp("2026-12-26", "20261226");
                assertTimestamp("2026-12-27", "20261227");
                assertTimestamp("2026-12-28", "20261228");
                assertTimestamp("2026-12-29", "20261229");
                assertTimestamp("2026-12-31", "20261231");
                assertTimestamp("2027-01-01", "20270101");

                // With ISO week rules, Jan 1, 2021 belongs to week 53 of 2020.
                assertTimestamp("2021-01-01", "20210101");
                assertTimestamp("2026-06-15", "20260615");
            }
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, previousLocale);
            TimeZone.setDefault(previousTimeZone);
        }
    }

    private void assertTimestamp(String date, String runDate) {
        VDPGenerationRecord gen = new VDPGenerationRecord();
        RunControlWriter.setGenerationTimestamp(gen,
                Date.from(Instant.parse(date + "T08:26:28Z")));

        assertEquals(date, gen.getDate(), "VDP generation date");
        assertEquals(runDate, gen.getRunDate(), "VDP run date");
        assertEquals("08:26:28", gen.getTime(), "VDP generation time");
    }
}
