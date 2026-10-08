package com.storebackend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.util.Assert;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;

@Configuration
public class RsaKeyConfiguration {
    @Bean
    public RsakeysConfig rsaKeys(Environment environment) throws IOException, GeneralSecurityException {
        String publicLocation = environment.getProperty("rsa.public-key", "");
        String privateLocation = environment.getProperty("rsa.private-key", "");
        boolean generate = environment.getProperty("rsa.generate-ephemeral-key", Boolean.class, false);

        if (generate) {
            Assert.state(Arrays.equals(environment.getActiveProfiles(), new String[]{"dev"}),
                    "Ephemeral RSA keys require dev to be the only active profile");
            Assert.state(publicLocation.isBlank() && privateLocation.isBlank(),
                    "Do not combine ephemeral RSA generation with configured key files");
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            var pair = generator.generateKeyPair();
            return new RsakeysConfig((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate());
        }

        Assert.state(!publicLocation.isBlank() && !privateLocation.isBlank(),
                "Configure both rsa.public-key and rsa.private-key as external file: URIs");
        try (InputStream publicStream = openKey(publicLocation);
             InputStream privateStream = openKey(privateLocation)) {
            RSAPublicKey publicKey = RsaKeyConverters.x509().convert(publicStream);
            RSAPrivateKey privateKey = RsaKeyConverters.pkcs8().convert(privateStream);
            Assert.state(publicKey.getModulus().bitLength() >= 2048 && privateKey.getModulus().bitLength() >= 2048,
                    "RSA keys must be at least 2048 bits");
            var signature = Signature.getInstance("SHA256withRSA");
            byte[] probe = "JWT key pair validation".getBytes(StandardCharsets.US_ASCII);
            signature.initSign(privateKey);
            signature.update(probe);
            byte[] signed = signature.sign();
            signature.initVerify(publicKey);
            signature.update(probe);
            Assert.state(signature.verify(signed), "RSA public and private keys do not match");
            return new RsakeysConfig(publicKey, privateKey);
        }
    }

    private InputStream openKey(String location) throws IOException {
        Assert.state(location.startsWith("file:"), "RSA keys must use external file: URIs; classpath keys are forbidden");
        return Files.newInputStream(Path.of(URI.create(location)));
    }
}
