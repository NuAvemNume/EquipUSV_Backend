package com.ip.equipusv.services;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class InstitutionalEmailTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "prof@usv.ro",
            "name.surname@student.usv.ro",
            "someone@usm.md",
            "someone@student.usm.md",
            "someone@usm.ro"
    })
    void shouldAcceptInstitutionalDomainsAndSubdomains(String email) {
        assertThat(InstitutionalEmail.isAllowed(email)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "someone@gmail.com",
            "someone@fakeusv.ro",
            "someone@usv.ro.evil.com",
            "usv.ro",
            "someone@usv.ro@gmail.com"
    })
    void shouldRejectOtherDomains(String email) {
        assertThat(InstitutionalEmail.isAllowed(email)).isFalse();
    }
}
