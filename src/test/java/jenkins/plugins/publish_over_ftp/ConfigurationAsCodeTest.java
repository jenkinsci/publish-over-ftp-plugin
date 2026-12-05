/*
 * The MIT License
 *
 * Copyright (C) 2010-2011 by Anthony Robinson
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

package jenkins.plugins.publish_over_ftp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.util.Secret;
import io.jenkins.plugins.casc.ConfigurationAsCode;
import io.jenkins.plugins.casc.ConfigurationContext;
import io.jenkins.plugins.casc.Configurator;
import io.jenkins.plugins.casc.ConfiguratorException;
import io.jenkins.plugins.casc.ConfiguratorRegistry;
import io.jenkins.plugins.casc.misc.ConfiguredWithCode;
import io.jenkins.plugins.casc.misc.JenkinsConfiguredWithCodeRule;
import io.jenkins.plugins.casc.misc.junit.jupiter.WithJenkinsConfiguredWithCode;
import io.jenkins.plugins.casc.model.Mapping;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import jenkins.plugins.publish_over_ftp.casc.BapFtpHostConfigurationConfigurator;
import jenkins.plugins.publish_over_ftp.options.FtpOverrideDefaults;
import jenkins.plugins.publish_over_ftp.options.FtpOverrideTransferDefaults;
import jenkins.plugins.publish_over_ftp.options.FtpPluginDefaults;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.junit.jupiter.api.Test;

@WithJenkinsConfiguredWithCode
class ConfigurationAsCodeTest {

    private static final String HOSTS = "unclassified:\n  ftpPublisher:\n    hostConfigurations:";
    private static final String DEFAULTS = "unclassified:\n  ftpPublisher:\n    defaults:\n      overrideDefaults:";

    @Test
    @ConfiguredWithCode("configuration-as-code.yml")
    void shouldImportAllSystemConfiguration(final JenkinsConfiguredWithCodeRule rule) {
        assertFullConfiguration(rule);
    }

    @Test
    @ConfiguredWithCode("configuration-as-code.yml")
    void shouldExportWithoutPlaintextPasswordsAndReapply(final JenkinsConfiguredWithCodeRule rule) throws Exception {
        String exported = rule.exportToString(true);

        // an attribute that fails to export is written as this text, and does not fail the export
        assertFalse(exported.contains("FAILED TO EXPORT"), exported);
        assertTrue(exported.contains("ftpPublisher:"));
        assertTrue(exported.contains("hostConfigurations:"));
        assertTrue(exported.contains("overrideDefaults:"));
        assertTrue(exported.contains("trustedCertificate:"));
        assertFalse(exported.contains("ftp-secret"));
        assertFalse(exported.contains("ftps-secret"));

        BapFtpPublisherPlugin.Descriptor descriptor = descriptor(rule);
        descriptor.setHostConfigurations(List.of());
        descriptor.setDefaults(new FtpPluginDefaults());

        apply(rule, exported);

        assertFullConfiguration(rule);
    }

    @Test
    @ConfiguredWithCode("minimal.yml")
    void shouldGiveOmittedHostAttributesTheFormDefaults(final JenkinsConfiguredWithCodeRule rule) {
        BapFtpPublisherPlugin.Descriptor descriptor = descriptor(rule);
        assertEquals(1, descriptor.getHostConfigurations().size());
        BapFtpHostConfiguration host = descriptor.getConfiguration("only-host");

        assertEquals("only.example.test", host.getHostname());
        assertEquals("minimal-secret", password(host));
        // not the 0 that JCasC supplies for a missing primitive
        assertEquals(BapFtpHostConfiguration.DEFAULT_PORT, host.getPort());
        assertEquals(BapFtpHostConfiguration.DEFAULT_TIMEOUT, host.getTimeout());
        assertFalse(host.isUseActiveData());
        assertFalse(host.isDisableMakeNestedDirs());
        assertFalse(host.isDisableRemoteVerification());
        assertFalse(host.isUseFtpOverTls());
        assertFalse(host.isUseImplicitTls());
        assertNull(host.getControlEncoding());
        assertNull(host.getTrustedCertificate());
        assertInstanceOf(FtpPluginDefaults.class, descriptor.getDefaults());
    }

    @Test
    @ConfiguredWithCode("minimal.yml")
    void shouldGiveHostAttributesWithoutUsableValueTheFormDefaults(final JenkinsConfiguredWithCodeRule rule)
            throws Exception {
        // JCasC leaves out a key that has no value, or a decimal number as its value
        apply(
                rule,
                HOSTS,
                "      - name: \"no-values\"",
                "        hostname: \"no-values.example.test\"",
                "        port:",
                "        timeout: 3.5");

        BapFtpHostConfiguration host = descriptor(rule).getConfiguration("no-values");
        assertEquals(BapFtpHostConfiguration.DEFAULT_PORT, host.getPort());
        assertEquals(BapFtpHostConfiguration.DEFAULT_TIMEOUT, host.getTimeout());
    }

    @Test
    @ConfiguredWithCode("partial.yml")
    void shouldKeepExplicitZeroTimeout(final JenkinsConfiguredWithCodeRule rule) {
        BapFtpHostConfiguration host = descriptor(rule).getConfiguration("no-timeout-host");
        assertEquals(0, host.getTimeout());
        assertEquals(BapFtpHostConfiguration.DEFAULT_PORT, host.getPort());
    }

    @Test
    @ConfiguredWithCode("partial.yml")
    void shouldFallBackToPluginDefaultsForOmittedOverrideGroups(final JenkinsConfiguredWithCodeRule rule)
            throws Exception {
        FtpOverrideDefaults defaults =
                assertInstanceOf(FtpOverrideDefaults.class, descriptor(rule).getDefaults());

        // the five omitted groups serve the plugin defaults to the job configuration forms
        FtpPluginDefaults pluginDefaults = new FtpPluginDefaults();
        assertSame(pluginDefaults.getInstanceConfig(), defaults.getInstanceConfig());
        assertSame(pluginDefaults.getParamPublish(), defaults.getParamPublish());
        assertSame(pluginDefaults.getPublisher(), defaults.getPublisher());
        assertSame(pluginDefaults.getPublisherLabel(), defaults.getPublisherLabel());
        assertSame(pluginDefaults.getTransfer(), defaults.getTransfer());
        // a job saved from a form with an empty pattern separator would split its Source files per character
        assertEquals("[, ]+", defaults.getTransfer().getPatternSeparator());

        // the group that was set is used, with the plugin default for the field it left out
        assertEquals(3, defaults.getRetry().getRetries());
        assertEquals(
                pluginDefaults.getRetry().getRetryDelay(), defaults.getRetry().getRetryDelay());

        // the fallback is not written back: only the group that was set is exported
        String exported = rule.exportToString(true);
        assertTrue(exported.contains("overrideRetry:"));
        assertFalse(exported.contains("overrideInstanceConfig:"));
        assertFalse(exported.contains("overrideParamPublish:"));
        assertFalse(exported.contains("overridePublisher:"));
        assertFalse(exported.contains("overridePublisherLabel:"));
        assertFalse(exported.contains("overrideTransfer:"));
    }

    @Test
    @ConfiguredWithCode("minimal.yml")
    void shouldFallBackToPluginDefaultsForOmittedFieldsOfAnOverrideGroup(final JenkinsConfiguredWithCodeRule rule)
            throws Exception {
        apply(
                rule,
                DEFAULTS,
                "        overrideInstanceConfig:",
                "          failOnError: true",
                "        overridePublisher:",
                "          verbose: true",
                "        overrideTransfer:",
                "          sourceFiles: \"docs/**/*.txt\"",
                "          asciiMode: true");

        FtpOverrideDefaults defaults =
                assertInstanceOf(FtpOverrideDefaults.class, descriptor(rule).getDefaults());
        assertFalse(defaults.getInstanceConfig().isAlwaysPublishFromMaster());
        assertFalse(defaults.getInstanceConfig().isContinueOnError());
        assertTrue(defaults.getInstanceConfig().isFailOnError());
        assertNull(defaults.getPublisher().getConfigName());
        assertFalse(defaults.getPublisher().isUseWorkspaceInPromotion());
        assertFalse(defaults.getPublisher().isUsePromotionTimestamp());
        assertTrue(defaults.getPublisher().isVerbose());
        assertEquals("docs/**/*.txt", defaults.getTransfer().getSourceFiles());
        assertTrue(defaults.getTransfer().isAsciiMode());
        assertFalse(defaults.getTransfer().isCleanRemote());
        assertEquals("[, ]+", defaults.getTransfer().getPatternSeparator());
        // the hosts were not part of this YAML, so they are kept
        assertEquals(1, descriptor(rule).getHostConfigurations().size());

        apply(rule, HOSTS + " []");
        assertTrue(descriptor(rule).getHostConfigurations().isEmpty());
    }

    @Test
    @ConfiguredWithCode("minimal.yml")
    void shouldRejectInvalidConfigurationAndKeepTheCurrentOne(final JenkinsConfiguredWithCodeRule rule)
            throws Exception {
        String name = "      - name: \"rejected\"";
        String hostname = "        hostname: \"rejected.example.test\"";
        String fullConfiguration = Files.readString(
                Path.of(getClass().getResource("configuration-as-code.yml").toURI()));

        // YAML -> the reason it is rejected for
        Map<String, String> invalid = new LinkedHashMap<>();
        invalid.put(yaml(HOSTS, "      - hostname: \"unnamed.example.test\""), "requires a name");
        invalid.put(yaml(HOSTS, "      - name: \" \"", hostname), "requires a name");
        invalid.put(yaml(HOSTS, name, "        username: \"jenkins\""), "requires a hostname");
        // an undefined secret source resolves to an empty string
        invalid.put(yaml(HOSTS, name, "        hostname: \"${FTP_HOST_THAT_IS_NOT_DEFINED}\""), "requires a hostname");
        invalid.put(
                yaml(HOSTS, name, hostname, "        port: ftp"),
                "'port' must be a whole number from 1 to 65535, but is 'ftp'");
        invalid.put(yaml(HOSTS, name, hostname, "        port: 0"), "'port' must be a whole number");
        invalid.put(yaml(HOSTS, name, hostname, "        port: 70000"), "'port' must be a whole number");
        invalid.put(yaml(HOSTS, name, hostname, "        timeout: \"30s\""), "'timeout' must be a whole number");
        invalid.put(yaml(HOSTS, name, hostname, "        timeout: -5"), "'timeout' must be a whole number");
        invalid.put(
                yaml(HOSTS, name, hostname, "        useFtpOverTls: \"enabled\""),
                "'useFtpOverTls' must be true or false, but is 'enabled'");
        invalid.put(
                yaml(HOSTS, name, hostname, "        useImplicitTls: true"), "useImplicitTls without useFtpOverTls");
        invalid.put(
                yaml(HOSTS, name, hostname, "        controlEncoding: \"no-such-charset\""),
                "controlEncoding that is not supported");
        // a folded block joins the lines of the certificate with spaces
        invalid.put(
                fullConfiguration.replace("trustedCertificate: |", "trustedCertificate: >"),
                "trustedCertificate that is not a PEM encoded X.509 certificate");
        invalid.put(
                yaml(DEFAULTS, "        overrideRetry:", "          retryDelay: -5"),
                "'retryDelay' must be a whole number");
        invalid.put(
                yaml(DEFAULTS, "        overrideRetry:", "          retries: \"three\""),
                "'retries' must be a whole number");

        for (Map.Entry<String, String> entry : invalid.entrySet()) {
            ConfiguratorException rejected =
                    assertThrows(ConfiguratorException.class, () -> apply(rule, entry.getKey()), entry.getKey());
            String trace = ExceptionUtils.getStackTrace(rejected);
            assertTrue(trace.contains(entry.getValue()), entry.getValue() + " not found in:\n" + trace);
        }

        BapFtpPublisherPlugin.Descriptor descriptor = descriptor(rule);
        assertEquals(1, descriptor.getHostConfigurations().size());
        assertEquals("only-host", descriptor.getHostConfigurations().get(0).getName());
        assertInstanceOf(FtpPluginDefaults.class, descriptor.getDefaults());
    }

    @Test
    @ConfiguredWithCode("minimal.yml")
    void shouldRejectInvalidHostWhenCheckingTheConfiguration(final JenkinsConfiguredWithCodeRule rule) {
        ConfiguratorRegistry registry = ConfiguratorRegistry.get();
        Configurator<BapFtpHostConfiguration> configurator = registry.lookupOrFail(BapFtpHostConfiguration.class);
        assertInstanceOf(BapFtpHostConfigurationConfigurator.class, configurator);

        // check() is what JCasC runs before it applies anything
        Mapping unnamed = new Mapping();
        unnamed.put("hostname", "unnamed.example.test");
        ConfiguratorException rejected = assertThrows(
                ConfiguratorException.class, () -> configurator.check(unnamed, new ConfigurationContext(registry)));
        assertTrue(rejected.getMessage().contains("requires a name"), rejected.getMessage());

        Mapping implicitTlsOnly = new Mapping();
        implicitTlsOnly.put("name", "implicit");
        implicitTlsOnly.put("hostname", "implicit.example.test");
        implicitTlsOnly.put("useImplicitTls", true);
        rejected = assertThrows(
                ConfiguratorException.class,
                () -> configurator.check(implicitTlsOnly, new ConfigurationContext(registry)));
        assertTrue(rejected.getMessage().contains("useImplicitTls without useFtpOverTls"), rejected.getMessage());
    }

    @Test
    @ConfiguredWithCode("minimal.yml")
    void shouldNotLogThePasswordWhileImporting(final JenkinsConfiguredWithCodeRule rule) throws Exception {
        List<String> messages = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(final LogRecord record) {
                messages.add(new SimpleFormatter().formatMessage(record));
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        };
        handler.setLevel(Level.ALL);
        Logger logger = Logger.getLogger("io.jenkins.plugins.casc");
        Level level = logger.getLevel();
        logger.setLevel(Level.ALL);
        logger.addHandler(handler);
        try {
            apply(
                    rule,
                    HOSTS,
                    "      - name: \"logged\"",
                    "        hostname: \"logged.example.test\"",
                    "        encryptedPassword: \"logged-secret\"");
        } finally {
            logger.removeHandler(handler);
            logger.setLevel(level);
        }

        assertEquals("logged-secret", password(descriptor(rule).getConfiguration("logged")));
        // JCasC logs the other constructor arguments at FINE level
        assertTrue(messages.stream().anyMatch(message -> message.contains("logged.example.test")));
        assertTrue(messages.stream().noneMatch(message -> message.contains("logged-secret")));
    }

    @Test
    @ConfiguredWithCode("minimal.yml")
    void shouldTolerateNullsAndUnnamedHostsSetFromCode(final JenkinsConfiguredWithCodeRule rule) {
        BapFtpPublisherPlugin.Descriptor descriptor = descriptor(rule);

        descriptor.setDefaults(null);
        assertInstanceOf(FtpPluginDefaults.class, descriptor.getDefaults());

        descriptor.setHostConfigurations(null);
        assertTrue(descriptor.getHostConfigurations().isEmpty());

        // a host can lose its name outside JCasC, for example in a hand-edited configuration file
        BapFtpHostConfiguration unnamed = host(null);
        BapFtpHostConfiguration named = host("named");
        descriptor.setHostConfigurations(new ArrayList<>(Arrays.asList(null, unnamed, named)));
        assertEquals(List.of(unnamed, named), descriptor.getHostConfigurations());
        assertSame(named, descriptor.getConfiguration("named"));
        assertNull(descriptor.getConfiguration("missing"));
        assertNull(descriptor.getConfiguration(null));
    }

    private static BapFtpHostConfiguration host(final String name) {
        return new BapFtpHostConfiguration(
                name,
                "code.example.test",
                "jenkins",
                "",
                "",
                BapFtpHostConfiguration.DEFAULT_PORT,
                BapFtpHostConfiguration.DEFAULT_TIMEOUT,
                false,
                null,
                false,
                false);
    }

    private static BapFtpPublisherPlugin.Descriptor descriptor(final JenkinsConfiguredWithCodeRule rule) {
        return rule.jenkins.getDescriptorByType(BapFtpPublisherPlugin.Descriptor.class);
    }

    private static String password(final BapFtpHostConfiguration host) {
        return Secret.toString(Secret.decrypt(host.getEncryptedPassword()));
    }

    private static String yaml(final String... lines) {
        return String.join("\n", lines);
    }

    private static void apply(final JenkinsConfiguredWithCodeRule rule, final String... lines) throws Exception {
        Path file = Files.createTempFile(rule.jenkins.getRootDir().toPath(), "ftp-casc-", ".yml");
        Files.writeString(file, yaml(lines));
        ConfigurationAsCode.get().configure(file.toString());
    }

    private static void assertFullConfiguration(final JenkinsConfiguredWithCodeRule rule) {
        BapFtpPublisherPlugin.Descriptor descriptor = descriptor(rule);
        assertEquals(2, descriptor.getHostConfigurations().size());

        BapFtpHostConfiguration primary = descriptor.getHostConfigurations().get(0);
        assertEquals("primary", primary.getName());
        assertEquals("files.example.test", primary.getHostname());
        assertEquals("jenkins", primary.getUsername());
        assertEquals("ftp-secret", password(primary));
        assertEquals("artifacts/releases", primary.getRemoteRootDir());
        assertEquals(2121, primary.getPort());
        assertEquals(45000, primary.getTimeout());
        assertTrue(primary.isUseActiveData());
        assertEquals("ISO-8859-1", primary.getControlEncoding());
        assertFalse(primary.isDisableMakeNestedDirs());
        assertTrue(primary.isDisableRemoteVerification());
        assertTrue(primary.isUseFtpOverTls());
        assertFalse(primary.isUseImplicitTls());
        assertTrue(primary.getTrustedCertificate().startsWith("-----BEGIN CERTIFICATE-----\nMIIBcjCC"));
        assertTrue(primary.getTrustedCertificate().endsWith("5zvCVoE=\n-----END CERTIFICATE-----"));

        BapFtpHostConfiguration implicitTls = descriptor.getHostConfigurations().get(1);
        assertEquals("implicit-tls", implicitTls.getName());
        assertEquals("secure.example.test", implicitTls.getHostname());
        assertEquals("deploy", implicitTls.getUsername());
        assertEquals("ftps-secret", password(implicitTls));
        assertEquals("/srv/releases", implicitTls.getRemoteRootDir());
        assertEquals(990, implicitTls.getPort());
        assertEquals(0, implicitTls.getTimeout());
        assertFalse(implicitTls.isUseActiveData());
        assertNull(implicitTls.getControlEncoding());
        assertTrue(implicitTls.isDisableMakeNestedDirs());
        assertFalse(implicitTls.isDisableRemoteVerification());
        assertTrue(implicitTls.isUseFtpOverTls());
        assertTrue(implicitTls.isUseImplicitTls());
        assertNull(implicitTls.getTrustedCertificate());

        FtpOverrideDefaults defaults = assertInstanceOf(FtpOverrideDefaults.class, descriptor.getDefaults());
        assertTrue(defaults.getOverrideInstanceConfig().isAlwaysPublishFromMaster());
        assertFalse(defaults.getOverrideInstanceConfig().isContinueOnError());
        assertTrue(defaults.getOverrideInstanceConfig().isFailOnError());
        assertEquals("FTP_PUBLISH", defaults.getOverrideParamPublish().getParameterName());
        assertEquals("primary", defaults.getOverridePublisher().getConfigName());
        assertTrue(defaults.getOverridePublisher().isUseWorkspaceInPromotion());
        assertFalse(defaults.getOverridePublisher().isUsePromotionTimestamp());
        assertTrue(defaults.getOverridePublisher().isVerbose());
        assertEquals("release", defaults.getOverridePublisherLabel().getLabel());
        assertEquals(4, defaults.getOverrideRetry().getRetries());
        assertEquals(15000, defaults.getOverrideRetry().getRetryDelay());

        FtpOverrideTransferDefaults transfer = defaults.getOverrideTransfer();
        assertEquals("target/*.zip", transfer.getSourceFiles());
        assertEquals("target/*-sources.zip", transfer.getExcludes());
        assertEquals("target", transfer.getRemovePrefix());
        assertEquals("'builds/'yyyy-MM-dd", transfer.getRemoteDirectory());
        assertTrue(transfer.isFlatten());
        assertTrue(transfer.isRemoteDirectorySDF());
        assertFalse(transfer.isCleanRemote());
        assertFalse(transfer.isAsciiMode());
        assertFalse(transfer.isNoDefaultExcludes());
        assertTrue(transfer.isMakeEmptyDirs());
        assertEquals("[;]+", transfer.getPatternSeparator());
    }
}
