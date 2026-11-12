package ma.emsi.dentagest.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Utilitaire de hachage cryptographique des mots de passe conformément à la règle de gestion RG-08.
 * Utilise l'algorithme standard SHA-256 (compatible avec SHA2(pwd, 256) de MySQL 8).
 */
public final class PasswordUtils {

    private PasswordUtils() {
        // Classe utilitaire non instanciable
    }

    /**
     * Génère l'empreinte hexadécimale SHA-256 d'un mot de passe en clair.
     *
     * @param plainPassword Le mot de passe en clair
     * @return L'empreinte SHA-256 en minuscules (64 caractères hexadécimaux)
     */
    public static String hashPassword(String plainPassword) {
        if (plainPassword == null) {
            throw new IllegalArgumentException("Le mot de passe ne peut pas être nul.");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(plainPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder(2 * encodedHash.length);
            for (byte b : encodedHash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algorithme SHA-256 non disponible dans la JVM.", e);
        }
    }

    /**
     * Vérifie si un mot de passe en clair correspond à une empreinte SHA-256 stockée.
     *
     * @param plainPassword Le mot de passe saisi
     * @param storedHash    L'empreinte SHA-256 stockée en base de données
     * @return true si les empreintes correspondent, false sinon
     */
    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null) {
            return false;
        }
        String computedHash = hashPassword(plainPassword);
        return MessageDigest.isEqual(
                computedHash.toLowerCase().getBytes(StandardCharsets.UTF_8),
                storedHash.toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }
}
