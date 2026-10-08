package com.storebackend.config;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RsaKeyConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(RsaKeyConfiguration.class);
    private static KeyPair pair;
    @TempDir
    Path directory;

    @BeforeAll
    static void generateTestKey() throws Exception {
        pair = generateKey(2048);
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "test", ""})
    void loadsExternalPemKeysForEveryDeploymentProfile(String profile) throws Exception {
        String[] locations = writePair(pair);
        runner.withPropertyValues("spring.profiles.active=" + profile, locations[0], locations[1]).run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(RsakeysConfig.class);
            var keys = context.getBean(RsakeysConfig.class);
            assertThat(keys.publicKey().getEncoded()).isEqualTo(pair.getPublic().getEncoded());
            assertThat(keys.privateKey().getEncoded()).isEqualTo(pair.getPrivate().getEncoded());
        });
    }

    @Test
    void resolvesEnvironmentFileLocationsThroughApplicationProperties() throws Exception {
        String[] locations = writePair(pair);
        runner.withInitializer(context -> context.getEnvironment().getPropertySources().addFirst(
                new SystemEnvironmentPropertySource("test-env", Map.of(
                        "RSA_PUBLIC_KEY", locations[0].substring("rsa.public-key=".length()),
                        "RSA_PRIVATE_KEY", locations[1].substring("rsa.private-key=".length())))))
                .withPropertyValues("rsa.public-key=${RSA_PUBLIC_KEY:}", "rsa.private-key=${RSA_PRIVATE_KEY:}")
                .run(context -> assertThat(context).hasNotFailed().hasSingleBean(RsakeysConfig.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "prod", "test", ""})
    void missingKeysFailWithoutGeneration(String profile) {
        runner.withPropertyValues("spring.profiles.active=" + profile).run(context ->
                assertThat(context).hasFailed().getFailure().hasRootCauseMessage(
                        "Configure both rsa.public-key and rsa.private-key as external file: URIs"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "production", "test", "", "dev,prod", "dev,staging"})
    void generationIsForbiddenOutsideSoleDevProfile(String profiles) {
        runner.withPropertyValues("spring.profiles.active=" + profiles, "rsa.generate-ephemeral-key=true")
                .run(context -> assertThat(context).hasFailed().getFailure().hasRootCauseMessage(
                        "Ephemeral RSA keys require dev to be the only active profile"));
    }

    @Test
    void explicitDevGenerationCreatesFreshKeysForEachContext() {
        var development = runner.withPropertyValues("spring.profiles.active=dev", "rsa.generate-ephemeral-key=true");
        development.run(first -> {
            assertThat(first).hasNotFailed();
            var keys = first.getBean(RsakeysConfig.class);
            assertThat(keys.publicKey().getModulus().bitLength()).isEqualTo(2048);
            assertThat(keys.privateKey().getModulus()).isEqualTo(keys.publicKey().getModulus());
            development.run(second -> {
                assertThat(second).hasNotFailed();
                assertThat(second.getBean(RsakeysConfig.class).publicKey()).isNotEqualTo(keys.publicKey());
            });
        });
        assertThat(directory).isEmptyDirectory();
    }

    @Test
    void generationCannotHideConfiguredKeys() throws Exception {
        runner.withPropertyValues(writePair(pair))
                .withPropertyValues("spring.profiles.active=dev", "rsa.generate-ephemeral-key=true")
                .run(context -> assertThat(context).hasFailed().getFailure().hasRootCauseMessage(
                        "Do not combine ephemeral RSA generation with configured key files"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rsa.public-key", "rsa.private-key"})
    void rejectsPartialConfiguration(String property) throws Exception {
        runner.withPropertyValues(writePair(pair)).withPropertyValues(property + "=")
                .run(context -> assertThat(context).hasFailed().getFailure().hasRootCauseMessage(
                        "Configure both rsa.public-key and rsa.private-key as external file: URIs"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rsa.public-key", "rsa.private-key"})
    void rejectsMalformedPem(String property) throws Exception {
        Path invalid = Files.writeString(directory.resolve("invalid.pem"), "invalid key material");
        runner.withPropertyValues(writePair(pair)).withPropertyValues(property + "=" + invalid.toUri())
                .run(context -> assertThat(context).hasFailed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"classpath:certs/pri.pem", "https://example.invalid/private.pem"})
    void rejectsBundledAndRemotePrivateKeys(String location) throws Exception {
        runner.withPropertyValues(writePair(pair)).withPropertyValues("rsa.private-key=" + location)
                .run(context -> assertThat(context).hasFailed().getFailure().hasRootCauseMessage(
                        "RSA keys must use external file: URIs; classpath keys are forbidden"));
    }

    @Test
    void missingFilesFailEvenInDevelopment() {
        runner.withPropertyValues("spring.profiles.active=dev",
                        "rsa.public-key=" + directory.resolve("missing-public.pem").toUri(),
                        "rsa.private-key=" + directory.resolve("missing-private.pem").toUri())
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void rejectsMismatchedPair() throws Exception {
        String[] locations = writePair(pair);
        Path other = writePem("other-private.pem", "PRIVATE KEY", generateKey(2048).getPrivate().getEncoded());
        runner.withPropertyValues(locations).withPropertyValues("rsa.private-key=" + other.toUri())
                .run(context -> assertThat(context).hasFailed().getFailure().hasRootCauseMessage(
                        "RSA public and private keys do not match"));
    }

    @Test
    void rejectsWeakRsaKeys() throws Exception {
        runner.withPropertyValues(writePair(generateKey(1024))).run(context ->
                assertThat(context).hasFailed().getFailure().hasRootCauseMessage("RSA keys must be at least 2048 bits"));
    }

    private String[] writePair(KeyPair keys) throws Exception {
        Path publicKey = writePem("public.pem", "PUBLIC KEY", keys.getPublic().getEncoded());
        Path privateKey = writePem("private.pem", "PRIVATE KEY", keys.getPrivate().getEncoded());
        return new String[]{"rsa.public-key=" + publicKey.toUri(), "rsa.private-key=" + privateKey.toUri()};
    }

    private Path writePem(String name, String type, byte[] encoded) throws Exception {
        return Files.writeString(directory.resolve(name), "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded)
                + "\n-----END " + type + "-----\n");
    }

    private static KeyPair generateKey(int bits) throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair();
    }
}
