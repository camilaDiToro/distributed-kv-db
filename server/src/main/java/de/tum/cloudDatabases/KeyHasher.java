package de.tum.cloudDatabases;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class KeyHasher {
    public static String md5hash(String toHash) {
        try {
            MessageDigest messageDigest = MessageDigest.getInstance("MD5");
            messageDigest.update(toHash.getBytes());
            byte[] digest = messageDigest.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02X", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) { // MD5 is valid so should not happen
            throw new RuntimeException("Could not hash the string because MD5 is not a valid algorithm to hash", e);
        }
    }
}
