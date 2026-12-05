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

package jenkins.plugins.publish_over_ftp.casc;

import hudson.Extension;
import io.jenkins.plugins.casc.ConfigurationContext;
import io.jenkins.plugins.casc.ConfiguratorException;
import io.jenkins.plugins.casc.impl.configurators.DataBoundConfigurator;
import io.jenkins.plugins.casc.model.CNode;
import io.jenkins.plugins.casc.model.Mapping;
import java.io.ByteArrayInputStream;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.util.List;
import jenkins.plugins.publish_over_ftp.BapFtpHostConfiguration;
import org.apache.commons.lang3.StringUtils;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * JCasC configurator for {@link BapFtpHostConfiguration}. Gives an omitted {@code port} or {@code timeout} the same
 * default as the configuration form, and rejects a host that could not be used: one without a name or a hostname, or
 * with a value that JCasC would bind as something other than what the YAML says.
 */
@Extension(optional = true)
@Restricted(NoExternalUse.class)
public class BapFtpHostConfigurationConfigurator extends DataBoundConfigurator<BapFtpHostConfiguration> {

    private static final String PORT = "port";
    private static final String TIMEOUT = "timeout";
    private static final String PASSWORD = "encryptedPassword";
    private static final int MAX_PORT = 65535;
    private static final List<String> FLAGS = List.of(
            "useActiveData", "disableMakeNestedDirs", "disableRemoteVerification", "useFtpOverTls", "useImplicitTls");

    public BapFtpHostConfigurationConfigurator() {
        super(BapFtpHostConfiguration.class);
    }

    /**
     * Builds the host from its constructor parameters. An omitted {@code port} or {@code timeout} takes the default of
     * the configuration form. Both are primitive constructor parameters, for which JCasC otherwise supplies 0: an
     * unusable port and no timeout at all. A value that JCasC cannot parse is rejected, as it would also bind as 0, or
     * as false for a flag such as {@code useFtpOverTls}.
     */
    @Override
    protected BapFtpHostConfiguration instance(final Mapping mapping, final ConfigurationContext context)
            throws ConfiguratorException {
        YamlValues.requireInteger(this, mapping, context, PORT, 1, MAX_PORT);
        YamlValues.requireInteger(this, mapping, context, TIMEOUT, 0, Integer.MAX_VALUE);
        for (String flag : FLAGS) {
            YamlValues.requireBoolean(this, mapping, context, flag);
        }
        Mapping withDefaults = YamlValues.withDefault(mapping, PORT, BapFtpHostConfiguration.DEFAULT_PORT);
        withDefaults = YamlValues.withDefault(withDefaults, TIMEOUT, BapFtpHostConfiguration.DEFAULT_TIMEOUT);

        // The password is set here and not by the constructor: JCasC logs constructor arguments at FINE level, and
        // cannot tell that this String parameter is a password.
        final CNode password = withDefaults.remove(PASSWORD);
        final BapFtpHostConfiguration host = super.instance(withDefaults, context);
        if (password != null) {
            host.setPassword(YamlValues.resolve(password, context));
        }
        return host;
    }

    /**
     * Validates the host once its constructor and setters have run. JCasC calls this method both when it checks a
     * configuration and when it applies one, so an invalid host is rejected before anything is changed.
     */
    @Override
    protected void configure(
            final Mapping config,
            final BapFtpHostConfiguration instance,
            final boolean dryrun,
            final ConfigurationContext context)
            throws ConfiguratorException {
        super.configure(config, instance, dryrun, context);
        validate(instance);
    }

    private void validate(final BapFtpHostConfiguration host) throws ConfiguratorException {
        // jobs look a host up by name
        if (StringUtils.isBlank(host.getName())) {
            throw new ConfiguratorException(this, "Every ftpPublisher host configuration requires a name");
        }
        final String prefix = "Host configuration '" + host.getName() + "' ";
        if (host.getHostnameTrimmed() == null) {
            throw new ConfiguratorException(this, prefix + "requires a hostname");
        }
        if (host.isUseImplicitTls() && !host.isUseFtpOverTls()) {
            throw new ConfiguratorException(
                    this, prefix + "sets useImplicitTls without useFtpOverTls, which would connect without TLS");
        }
        final String controlEncoding = host.getControlEncoding();
        if (controlEncoding != null && !isSupportedCharset(controlEncoding)) {
            throw new ConfiguratorException(
                    this, prefix + "has a controlEncoding that is not supported: '" + controlEncoding + "'");
        }
        final String trustedCertificate = host.getTrustedCertificate();
        if (trustedCertificate != null) {
            try {
                CertificateFactory.getInstance("X.509")
                        .generateCertificate(new ByteArrayInputStream(trustedCertificate.getBytes()));
            } catch (CertificateException e) {
                throw new ConfiguratorException(
                        this,
                        prefix + "has a trustedCertificate that is not a PEM encoded X.509 certificate. "
                                + "Write it as a YAML literal block (|), which keeps the line breaks",
                        e);
            }
        }
    }

    private static boolean isSupportedCharset(final String name) {
        try {
            return Charset.isSupported(name);
        } catch (IllegalCharsetNameException e) {
            return false;
        }
    }
}
