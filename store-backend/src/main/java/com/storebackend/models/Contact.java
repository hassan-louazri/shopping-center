package com.storebackend.models;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** The two address fields are a pair. Pickup contacts can omit both. */
public record Contact(String name, String phone, String country, String address) {
    public static final List<String> COUNTRIES = Stream.concat(
            Arrays.stream(Locale.getISOCountries())
                    .map(code -> new Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH)),
            Stream.of("USA", "UK"))
            .distinct().sorted().toList();

    public boolean valid(boolean addressRequired) {
        if (name == null || name.isBlank() || name.length() > 120 || !validPhone(phone)) return false;
        if (!addressRequired && country == null && address == null) return true;
        return address != null && !address.isBlank() && address.length() <= 500
                && country != null && country.length() <= 100 && COUNTRIES.stream().anyMatch(country::equalsIgnoreCase);
    }

    private static boolean validPhone(String phone) {
        // Preserve ten-digit local numbers and allow grouped international numbers.
        if (phone == null || phone.length() > 30) return false;
        return phone.matches("[0-9]{10}") || phone.matches("\\+[1-9][0-9]*(?:[ -][0-9]+)*")
                && phone.replace(" ", "").replace("-", "").matches("\\+[1-9][0-9]{7,14}");
    }
}
