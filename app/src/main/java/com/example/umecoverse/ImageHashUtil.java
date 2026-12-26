
package com.example.umecoverse;

import android.content.Context;
import android.net.Uri;

import java.io.InputStream;
import java.security.MessageDigest;

// FR2.2: SHA-256 fingerprint of a photo, used to block
// duplicate submissions across scans and challenges.
public final class ImageHashUtil {

    private ImageHashUtil() {
    }

    public static String computeHash(Context context, Uri uri) {

        try (InputStream in =
                     context.getContentResolver().openInputStream(uri)) {

            if (in == null) return null;

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] buffer = new byte[8192];
            int bytesRead;

            while ((bytesRead = in.read(buffer)) != -1) {
                digest.update(buffer, 0, bytesRead);
            }

            StringBuilder hex = new StringBuilder();

            for (byte b : digest.digest()) {
                hex.append(String.format("%02x", b));
            }

            return hex.toString();

        } catch (Exception e) {
            return null;
        }
    }
}
