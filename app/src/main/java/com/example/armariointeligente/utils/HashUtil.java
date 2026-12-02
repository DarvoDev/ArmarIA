package com.example.armariointeligente.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * Contraseñas con SHA-256 y sal. Se guarda en SQLite como "sal:hash" (ambos en hexadecimal).
 * Dueño: Integrante 1.
 */
public final class HashUtil {

    private HashUtil() {
    }

    /** Crea el texto a guardar para una contraseña nueva. */
    public static String crear(String contrasena) {
        String sal = generarSal();
        return sal + ":" + sha256(sal + contrasena);
    }

    /** Revisa una contraseña contra lo guardado ("sal:hash"). */
    public static boolean verificar(String contrasena, String guardado) {
        if (guardado == null || !guardado.contains(":")) return false;
        String[] partes = guardado.split(":", 2);
        return partes[1].equals(sha256(partes[0] + contrasena));
    }

    private static String generarSal() {
        byte[] sal = new byte[16];
        new SecureRandom().nextBytes(sal);
        return aHex(sal);
    }

    private static String sha256(String texto) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return aHex(md.digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e); // SHA-256 siempre existe en Android
        }
    }

    private static String aHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
