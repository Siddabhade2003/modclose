package com.example.dpd1.fyers;

import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FyersLogReaderTest {
    @Test void parsesQuotedAuditAddressesAndEscapedQuotes() throws Exception {
        String csv = "client_id,DpCode,new_address_corresponding\n"
            + "XM37381,1208940005182243,\"S/O Name, Street \"\"A\"\"\"\n";
        try (FyersLogReader.CsvReader reader = new FyersLogReader.CsvReader(new StringReader(csv))) {
            assertEquals(List.of("client_id", "DpCode", "new_address_corresponding"), reader.next());
            assertEquals(List.of("XM37381", "1208940005182243", "S/O Name, Street \"A\""), reader.next());
            assertNull(reader.next());
        }
    }

    @Test void parsesNewlineWithinQuotedAuditAddress() throws Exception {
        String csv = "client_id,DpCode,new_address_corresponding\n"
            + "XM37381,1208940005182243,\"Line one\nLine two\"\n";
        try (FyersLogReader.CsvReader reader = new FyersLogReader.CsvReader(new StringReader(csv))) {
            reader.next();
            assertEquals(List.of("XM37381", "1208940005182243", "Line one\nLine two"), reader.next());
        }
    }
}
