package com.example.dpd1;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class Dpd1FileNameTest {
    @Test void acceptsDayAndMonthWithOrWithoutYear() {
        for (String name : new String[]{"08DPD1UX 5 OCT", "08DPD1UX 05 oct", "08DPD1UX 5OCT", "08DPD1UX  5  OCT  2026", "08DPD1UX 5Oct2026", "08DPD1UX.05102026"}) {
            assertEquals(LocalDate.of(2026,10,5), Dpd1FileName.parseDate(name,2026).orElseThrow());
        }
        assertEquals("20261005", Dpd1FileName.accountDate("08DPD1UX 5 OCT",2026));
        assertEquals("20271005", Dpd1FileName.accountDate("08DPD1UX 5 OCT",2027));
        assertEquals("20261005", Dpd1FileName.accountDate("08DPD1UX 5 OCT 2026",2027));
    }
    @Test void rejectsInvalidDatesAndArchivedNames() {
        for (String name : new String[]{"08DPD1UX 31 FEB", "08DPD1UX 0 OCT", "08DPD1UX 5 FOO", "08DPD1UX 5 OCT-processed", "08DPD1UX 5 OCT.txt", "08DPD1UX 5 OCT 26", "08DPD1UX 29 FEB"}) {
            assertTrue(Dpd1FileName.parseDate(name,2026).isEmpty(), name);
        }
        assertTrue(Dpd1FileName.parseDate("08DPD1UX 29 FEB",2024).isPresent());
        assertEquals("08DPD1UX 5 OCT-processed", ProcessedFiles.processedName("08DPD1UX 5 OCT"));
    }
}
