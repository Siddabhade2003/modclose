package com.example.dpd1;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class Dpd1ReaderTest {
    @TempDir Path directory;
    @Test void byteResumePreservesEmptyValuesAndUtf8() throws Exception {
        String first="BOID 1200000000000001\r\n1~0001~C2702~Family Account Flag~~N\r\n2~0001~C1049~Address~old~café\r\n";
        String second="BOID 1200000000000002\r\n1~0001~C1012~Occupation~PV~";
        Path p=directory.resolve("input"); Files.writeString(p,first+second);
        long boundary=first.getBytes(StandardCharsets.UTF_8).length;
        try(Dpd1Reader r=new Dpd1Reader(p,0,StandardCharsets.UTF_8)) {
            Dpd1Reader.Record a=r.next();
            assertNull(a.error); assertEquals(2,a.changes.size()); assertEquals("",a.changes.get(0).fields[4]);
            assertEquals("café",a.changes.get(1).fields[5]); assertEquals(boundary,a.end);
            r.reopen(boundary);
            Dpd1Reader.Record b=r.next();
            assertNull(b.error); assertEquals("1200000000000002",b.boid);
            assertEquals("",b.changes.get(0).fields[5]); assertEquals(Files.size(p),b.end); assertNull(r.next());
        }
    }
    @Test void rejectsWholeMalformedBlockWithoutLosingNextBoid() throws Exception {
        Path p=directory.resolve("input");
        Files.writeString(p,"BOID 1200000000000001\n1~0001~C1~label~old~new\nbad~line\nBOID 1200000000000002\n1~0001~C2~label~a~b\n");
        try(Dpd1Reader r=new Dpd1Reader(p,0,StandardCharsets.UTF_8)) {
            assertNotNull(r.next().error); assertNull(r.next().error); assertNull(r.next());
        }
    }
    @Test void invalidHeaderAndEmptyRecordAreRejected() throws Exception {
        Path p=directory.resolve("input");
        Files.writeString(p,"not a header\nBOID 1200000000000001\n");
        try(Dpd1Reader r=new Dpd1Reader(p,0,StandardCharsets.UTF_8)) {
            assertNotNull(r.next().error); assertNotNull(r.next().error);
        }
    }
    @Test void preservesEmptyLeadingFieldsUsedByReferenceFile() throws Exception {
        Path p=directory.resolve("input");
        Files.writeString(p,"BOID 1200000000000001\n~~C1~Label~~N\n");
        try(Dpd1Reader r=new Dpd1Reader(p,0,StandardCharsets.UTF_8)) {
            Dpd1Reader.Record record=r.next(); assertNull(record.error);
            assertEquals("",record.changes.get(0).fields[0]); assertEquals("",record.changes.get(0).fields[1]);
        }
    }
    @Test void acceptsVariableWidthChangesAndPreservesUncertainValues() throws Exception {
        Path p=directory.resolve("input");
        Files.writeString(p,"BOID 1200000000000001\n1~0001~C1~Label~old\n\n"
                + "1~0001~C2~Label~a~b~~\n1~0001~C3~Label~old~part~new\n"
                + "1~0001~C4\n1~0001~C5~Label~~\n");
        try (Dpd1Reader reader=new Dpd1Reader(p,0,StandardCharsets.UTF_8)) {
            var record=reader.next();
            assertNull(record.error);
            assertEquals(5,record.changes.size());
            var shortLine=record.changes.get(0);
            assertEquals("old",shortLine.fields[4]); assertNull(shortLine.fields[5]);
            assertEquals("MISSING_FIELDS",shortLine.mappingStatus);
            var extraEmpty=record.changes.get(1);
            assertEquals("b",extraEmpty.fields[5]); assertEquals(8,extraEmpty.rawFields.length);
            assertEquals("EXTRA_TRAILING_EMPTY_FIELDS",extraEmpty.mappingStatus);
            var ambiguous=record.changes.get(2);
            assertNull(ambiguous.fields[4]); assertNull(ambiguous.fields[5]);
            assertEquals("new",ambiguous.rawFields[6]);
            assertEquals("AMBIGUOUS_EXTRA_FIELDS",ambiguous.mappingStatus);
            var raw=new tools.jackson.databind.ObjectMapper().readTree(Dpd1Store.mappingMetadata(ambiguous));
            assertEquals("new",raw.path("raw_fields").get(6).asText());
            assertNull(record.changes.get(3).fields[3]);
            assertEquals("",record.changes.get(4).fields[5]);
            assertEquals("{}",Dpd1Store.mappingMetadata(record.changes.get(4)));
            assertEquals(Files.size(p),record.end); assertNull(reader.next());
        }
    }
}
