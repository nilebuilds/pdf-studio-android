package com.hasuna.pdfstudio;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class PdfWriterTest {

    private static byte[] build(String password, int pages) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (PdfWriter w = new PdfWriter(bos, password)) {
            for (int i = 0; i < pages; i++) {
                PdfWriter.Placement p = new PdfWriter.Placement();
                p.jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, 1, 2, 3, (byte) 0xFF, (byte) 0xD9};
                p.pw = 10;
                p.ph = 10;
                p.w = 100;
                p.h = 100;
                List<PdfWriter.Placement> l = new ArrayList<>();
                l.add(p);
                w.addPage(595, 842, l);
            }
            w.finish();
        }
        return bos.toByteArray();
    }

    @Test
    public void plainPdfHasStructure() throws Exception {
        String s = new String(build("", 3), StandardCharsets.ISO_8859_1);
        assertTrue(s.startsWith("%PDF-1.4"));
        assertTrue(s.contains("/Count 3"));
        assertTrue(s.trim().endsWith("%%EOF"));
        assertTrue(!s.contains("/Encrypt"));
    }

    @Test
    public void passwordPdfIsEncrypted() throws Exception {
        String s = new String(build("secret", 1), StandardCharsets.ISO_8859_1);
        assertTrue(s.contains("/Encrypt 3 0 R"));
        assertTrue(s.contains("/Filter /Standard"));
    }

    @Test
    public void rc4MatchesKnownVector() {
        // RFC 6229 style check: key "Key", plaintext "Plaintext"
        byte[] out = PdfWriter.rc4("Key".getBytes(StandardCharsets.US_ASCII), "Plaintext".getBytes(StandardCharsets.US_ASCII));
        byte[] expected = {(byte) 0xBB, (byte) 0xF3, 0x16, (byte) 0xE8, (byte) 0xD9, 0x40, (byte) 0xAF, 0x0A, (byte) 0xD3};
        assertArrayEquals(expected, out);
        assertEquals(9, out.length);
    }
}
