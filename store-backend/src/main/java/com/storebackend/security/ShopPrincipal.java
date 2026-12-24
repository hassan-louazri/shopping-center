package com.storebackend.security;

import com.storebackend.entities.User;
import org.springframework.security.core.authority.AuthorityUtils;

/** Capture the credential version from the same read as the password check. */
public final class ShopPrincipal extends org.springframework.security.core.userdetails.User {
    public static final String ISSUER = "Store_Hsina";
    private final long credentialVersion;

    ShopPrincipal(User account) {
        super(account.getId(), account.getPasswordHash(), AuthorityUtils.createAuthorityList(
                "ADMIN".equals(account.getRole()) ? new String[]{"USER", "ADMIN"} : new String[]{"USER"}));
        this.credentialVersion = account.getCredentialVersion();
    }

    public long credentialVersion() {
        return credentialVersion;
    }
}
