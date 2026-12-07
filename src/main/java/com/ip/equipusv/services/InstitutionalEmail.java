package com.ip.equipusv.services;

import java.util.List;

/**
 * Institutional domains allowed to register, including their subdomains
 * (for example name@student.usv.ro). Kept in sync with the frontend check.
 */
final class InstitutionalEmail {

    static final String REQUIREMENT =
            "Registration requires an institutional email address (usv.ro, usm.md or usm.ro, including subdomains such as student.usv.ro)";

    private static final List<String> DOMAINS = List.of("usv.ro", "student.usv.ro", "usm.ro");

    private InstitutionalEmail() {
    }

    static boolean isAllowed(String normalizedEmail) {
        if (normalizedEmail == null) {
            return false;
        }
        int at = normalizedEmail.lastIndexOf('@');
        if (at < 0) {
            return false;
        }
        String domain = normalizedEmail.substring(at + 1);
        return DOMAINS.stream()
                .anyMatch(allowed -> domain.equals(allowed) || domain.endsWith("." + allowed));
    }
}
