package com.hasuna.pdfstudio;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Minimal self-contained PDF writer. Pages are JPEG images (DCTDecode), so file size is
 * fully controlled by the caller. Optional password protection uses the standard security
 * handler (RC4 128-bit, revision 3), which every PDF reader supports.
 */
final class PdfWriter implements Closeable {

    static final class Placement {
        byte[] jpeg;
        int pw, ph;
        float x, y, w, h;
        boolean border;
    }

    private static final byte[] PAD = {
            0x28, (byte) 0xBF, 0x4E, 0x5E, 0x4E, 0x75, (byte) 0x8A, 0x41, 0x64, 0x00, 0x4E, 0x56,
            (byte) 0xFF, (byte) 0xFA, 0x01, 0x08, 0x2E, 0x2E, 0x00, (byte) 0xB6, (byte) 0xD0, 0x68,
            0x3E, (byte) 0x80, 0x2F, 0x0C, (byte) 0xA9, (byte) 0xFE, 0x64, 0x53, 0x69, 0x7A};
    private static final int PERMISSIONS = -4; // everything allowed once opened

    private final OutputStream out;
    private long pos;
    private final Map<Integer, Long> offsets = new HashMap<>();
    private final List<Integer> pageIds = new ArrayList<>();
    private int nextId = 4; // 1 catalog, 2 pages, 3 encryption dictionary (or null)
    private byte[] key, oEntry, uEntry, fileId;

    PdfWriter(OutputStream out, String userPassword) throws IOException {
        this.out = out;
        write("%PDF-1.4\n");
        write(new byte[]{'%', (byte) 0xE2, (byte) 0xE3, (byte) 0xCF, (byte) 0xD3, '\n'});
        if (userPassword != null && !userPassword.isEmpty()) setupEncryption(userPassword);
    }

    void addPage(float pageW, float pageH, List<Placement> items) throws IOException {
        int pageId = nextId++;
        int contentId = nextId++;
        int[] imgIds = new int[items.size()];
        StringBuilder c = new StringBuilder();
        c.append(String.format(Locale.US, "1 1 1 rg 0 0 %.2f %.2f re f\n", pageW, pageH));
        StringBuilder xo = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            Placement p = items.get(i);
            imgIds[i] = nextId++;
            streamObj(imgIds[i], String.format(Locale.US,
                    "/Type /XObject /Subtype /Image /Width %d /Height %d /ColorSpace /DeviceRGB "
                            + "/BitsPerComponent 8 /Filter /DCTDecode", p.pw, p.ph), p.jpeg);
            c.append(String.format(Locale.US, "q %.2f 0 0 %.2f %.2f %.2f cm /Im%d Do Q\n",
                    p.w, p.h, p.x, p.y, i));
            if (p.border) {
                c.append(String.format(Locale.US, "0.7 G 0.6 w %.2f %.2f %.2f %.2f re S\n",
                        p.x, p.y, p.w, p.h));
            }
            xo.append("/Im").append(i).append(' ').append(imgIds[i]).append(" 0 R ");
        }
        streamObj(contentId, "", c.toString().getBytes(StandardCharsets.US_ASCII));
        beginObj(pageId);
        write(String.format(Locale.US,
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.2f %.2f] /Resources << /XObject << %s>> >> "
                        + "/Contents %d 0 R >>\nendobj\n", pageW, pageH, xo, contentId));
        pageIds.add(pageId);
    }

    int pageCount() {
        return pageIds.size();
    }

    void finish() throws IOException {
        beginObj(1);
        write("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        StringBuilder kids = new StringBuilder();
        for (int id : pageIds) kids.append(id).append(" 0 R ");
        beginObj(2);
        write("<< /Type /Pages /Kids [" + kids + "] /Count " + pageIds.size() + " >>\nendobj\n");
        beginObj(3);
        if (key != null) {
            write("<< /Filter /Standard /V 2 /R 3 /Length 128 /P " + PERMISSIONS + " /O <" + hex(oEntry)
                    + "> /U <" + hex(uEntry) + "> >>\nendobj\n");
        } else {
            write("null\nendobj\n");
        }
        long xref = pos;
        int size = nextId;
        StringBuilder x = new StringBuilder("xref\n0 " + size + "\n0000000000 65535 f \n");
        for (int i = 1; i < size; i++) {
            x.append(String.format(Locale.US, "%010d 00000 n \n", offsets.get(i)));
        }
        write(x.toString());
        StringBuilder t = new StringBuilder("trailer\n<< /Size " + size + " /Root 1 0 R");
        if (key != null) {
            t.append(" /Encrypt 3 0 R /ID [<").append(hex(fileId)).append("> <").append(hex(fileId)).append(">]");
        }
        t.append(" >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        write(t.toString());
        out.flush();
    }

    @Override
    public void close() throws IOException {
        out.close();
    }

    // ---- low level ----

    private void write(String s) throws IOException {
        write(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    private void write(byte[] b) throws IOException {
        out.write(b);
        pos += b.length;
    }

    private void beginObj(int id) throws IOException {
        offsets.put(id, pos);
        write(id + " 0 obj\n");
    }

    private void streamObj(int id, String dict, byte[] data) throws IOException {
        byte[] d = key == null ? data : rc4(objectKey(id), data);
        beginObj(id);
        write("<< " + dict + " /Length " + d.length + " >>\nstream\n");
        write(d);
        write("\nendstream\nendobj\n");
    }

    // ---- encryption (PDF 1.4 standard security handler, R3) ----

    private void setupEncryption(String password) {
        SecureRandom rnd = new SecureRandom();
        fileId = new byte[16];
        rnd.nextBytes(fileId);
        byte[] ownerRaw = new byte[16];
        rnd.nextBytes(ownerRaw);
        byte[] padUser = pad(password.getBytes(StandardCharsets.ISO_8859_1));
        byte[] padOwner = pad(ownerRaw);

        byte[] h = md5(padOwner);
        for (int i = 0; i < 50; i++) h = md5(h);
        byte[] ok = java.util.Arrays.copyOf(h, 16);
        byte[] t = rc4(ok, padUser);
        for (int i = 1; i <= 19; i++) t = rc4(xor(ok, i), t);
        oEntry = t;

        byte[] p = {(byte) PERMISSIONS, (byte) (PERMISSIONS >> 8), (byte) (PERMISSIONS >> 16), (byte) (PERMISSIONS >> 24)};
        h = md5(concat(padUser, oEntry, p, fileId));
        for (int i = 0; i < 50; i++) h = md5(java.util.Arrays.copyOf(h, 16));
        key = java.util.Arrays.copyOf(h, 16);

        t = rc4(key, md5(concat(PAD, fileId)));
        for (int i = 1; i <= 19; i++) t = rc4(xor(key, i), t);
        uEntry = concat(t, new byte[16]);
    }

    private byte[] objectKey(int id) {
        byte[] ext = {(byte) id, (byte) (id >> 8), (byte) (id >> 16), 0, 0};
        return java.util.Arrays.copyOf(md5(concat(key, ext)), 16);
    }

    private static byte[] pad(byte[] pw) {
        byte[] r = new byte[32];
        int n = Math.min(32, pw.length);
        System.arraycopy(pw, 0, r, 0, n);
        System.arraycopy(PAD, 0, r, n, 32 - n);
        return r;
    }

    private static byte[] xor(byte[] k, int v) {
        byte[] r = new byte[k.length];
        for (int i = 0; i < k.length; i++) r[i] = (byte) (k[i] ^ v);
        return r;
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (byte[] p : parts) b.write(p, 0, p.length);
        return b.toByteArray();
    }

    private static byte[] md5(byte[] in) {
        try {
            return MessageDigest.getInstance("MD5").digest(in);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] rc4(byte[] key, byte[] data) {
        int[] s = new int[256];
        for (int i = 0; i < 256; i++) s[i] = i;
        int j = 0;
        for (int i = 0; i < 256; i++) {
            j = (j + s[i] + (key[i % key.length] & 0xFF)) & 0xFF;
            int tmp = s[i]; s[i] = s[j]; s[j] = tmp;
        }
        byte[] r = new byte[data.length];
        int a = 0, b = 0;
        for (int n = 0; n < data.length; n++) {
            a = (a + 1) & 0xFF;
            b = (b + s[a]) & 0xFF;
            int tmp = s[a]; s[a] = s[b]; s[b] = tmp;
            r[n] = (byte) (data[n] ^ s[(s[a] + s[b]) & 0xFF]);
        }
        return r;
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format(Locale.US, "%02X", x & 0xFF));
        return sb.toString();
    }
}
