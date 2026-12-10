package com.example.dpd1.status;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
public final class FileFingerprint {
    private FileFingerprint(){}
    public static String sha256(Path file) throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new DigestInputStream(Files.newInputStream(file),md)){in.transferTo(OutputStream.nullOutputStream());}
        return HexFormat.of().formatHex(md.digest());
    }
}
