package com.storebackend.config;

import com.storebackend.models.Contact;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Shared by the checkout country picker and the inventory transaction. */
@Component
public class DeliveryCountries {
    private final List<String> names;

    public DeliveryCountries(@Value("${shop.delivery-countries:*}") String setting) {
        if ("*".equals(setting.strip())) {
            names = Contact.COUNTRIES;
            return;
        }
        var supported = Locale.getISOCountries(Locale.IsoCountryCode.PART1_ALPHA2);
        var selected = new TreeSet<String>();
        for (String entry : setting.split(",", -1)) {
            String code = entry.strip().toUpperCase(Locale.ROOT);
            if (!supported.contains(code)) {
                throw new IllegalArgumentException("Use ISO two-letter country codes in SHOP_DELIVERY_COUNTRIES or * for all");
            }
            selected.add(new Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH));
            if (code.equals("GB")) selected.add("UK");
            if (code.equals("US")) selected.add("USA");
        }
        names = List.copyOf(selected);
    }

    public List<String> names() {
        return names;
    }

    public boolean includes(String country) {
        return names.stream().anyMatch(name -> name.equalsIgnoreCase(country));
    }
}
