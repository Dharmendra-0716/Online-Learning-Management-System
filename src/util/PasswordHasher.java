package util;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 210_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;

    /**
     * L2 / M1: a fixed dummy hash. verify() against it costs the
     * same ~210k PBKDF2 iterations as a real password check, so
     * logging in with an unknown email takes as long as with a
     * known one and the timing oracle in the review is closed.
     * The dummy password is never a real account password.
     */
    private static final String DUMMY_HASH =
            hash("dummy-password-that-matches-no-account");

    private PasswordHasher() {
    }

    /** Runs the dummy verify (same cost as a real check). Returns false always. */
    public static boolean dummyVerify(String password) {
        return verify(password, DUMMY_HASH);
    }

    /** Stored iteration count of a hash, or -1 when malformed/out of range. */
    public static int iterationsOf(String storedHash) {
        if (storedHash == null) {
            return -1;
        }
        try {
            String[] parts = storedHash.split(":");
            if (parts.length != 3) {
                return -1;
            }
            int iterations = Integer.parseInt(parts[0]);
            if (iterations < 1_000 || iterations > 1_000_000) {
                return -1;
            }
            return iterations;
        } catch (Exception e) {
            return -1;
        }
    }

    /** L2: true when the stored hash was made with fewer iterations than the current policy. */
    public static boolean needsRehash(String storedHash) {
        int iterations = iterationsOf(storedHash);
        return iterations != -1 && iterations < ITERATIONS;
    }

    public static String hash(String password) {

        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);

        try {

            byte[] hash =
                    derive(password.toCharArray(), salt, ITERATIONS);

            return ITERATIONS + ":"
                    + Base64.getEncoder().encodeToString(salt)
                    + ":"
                    + Base64.getEncoder().encodeToString(hash);

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Unable to secure the password.",
                    exception
            );
        }
    }

    public static boolean verify(
            String password,
            String storedHash) {

        try {

            String[] parts = storedHash.split(":");

            if (parts.length != 3) {
                return false;
            }

            int iterations = Integer.parseInt(parts[0]);
            // Fix 6: a tampered hash row with a huge iteration
            // count would hang the login thread. Reject anything
            // outside a sane range (the app itself uses 210,000).
            if (iterations < 1_000 || iterations > 1_000_000) {
                return false;
            }

            byte[] salt =
                    Base64.getDecoder().decode(parts[1]);

            byte[] expectedHash =
                    Base64.getDecoder().decode(parts[2]);

            byte[] actualHash =
                    derive(
                            password.toCharArray(),
                            salt,
                            iterations
                    );

            return java.security.MessageDigest.isEqual(
                    actualHash,
                    expectedHash
            );

        } catch (Exception exception) {

            return false;
        }
    }

    private static byte[] derive(
            char[] password,
            byte[] salt,
            int iterations)
            throws GeneralSecurityException {

        PBEKeySpec specification =
                new PBEKeySpec(
                        password,
                        salt,
                        iterations,
                        HASH_BITS
                );

        try {

            return SecretKeyFactory
                    .getInstance(ALGORITHM)
                    .generateSecret(specification)
                    .getEncoded();

        } finally {

            specification.clearPassword();
        }
    }
}