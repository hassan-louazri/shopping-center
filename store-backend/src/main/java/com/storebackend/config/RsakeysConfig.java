package com.storebackend.config;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

public record RsakeysConfig(RSAPublicKey publicKey, RSAPrivateKey privateKey) {
}
