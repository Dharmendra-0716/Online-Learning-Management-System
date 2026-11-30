package main;

import util.PasswordHasher;

/**
 * Tiny CLI to generate a PBKDF2 password hash for seed.sql.
 * Usage: java -cp <classes> main.GeneratePasswordHash 'YourPassword123'
 * Prints the hash to paste into seed.sql — never commit a plaintext
 * password. This replaces the old dead LMSApplication demo main.
 */
public class GeneratePasswordHash {
    public static void main(String[] args) {
        if (args.length != 1 || args[0].isBlank()) {
            System.err.println("Usage: GeneratePasswordHash <password>");
            System.exit(1);
        }
        System.out.println(PasswordHasher.hash(args[0]));
    }
}
