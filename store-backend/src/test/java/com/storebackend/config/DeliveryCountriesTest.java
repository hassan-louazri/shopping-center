package com.storebackend.config;

import com.storebackend.models.Contact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class DeliveryCountriesTest {
    @Test void unrestrictedMatchesProfileCountries() {
        assertThat(new DeliveryCountries("*").names()).isEqualTo(Contact.COUNTRIES);
    }

    @Test void supportsExistingCountryNamesAndAliases() {
        var destinations = new DeliveryCountries("gb, US, MA,ma");
        assertThat(destinations.names()).containsExactly("Morocco", "UK", "USA", "United Kingdom", "United States");
        assertThat(destinations.includes("morocco")).isTrue();
        assertThat(destinations.includes("France")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "ZZ", "MA,", "MA,*", "France"})
    void invalidConfigurationPreventsStartup(String value) {
        assertThatIllegalArgumentException().isThrownBy(() -> new DeliveryCountries(value))
                .withMessageContaining("SHOP_DELIVERY_COUNTRIES");
    }
}
