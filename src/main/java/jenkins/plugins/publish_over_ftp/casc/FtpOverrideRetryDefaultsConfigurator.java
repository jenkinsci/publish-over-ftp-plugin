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
import io.jenkins.plugins.casc.model.Mapping;
import jenkins.plugins.publish_over.options.RetryOptions;
import jenkins.plugins.publish_over_ftp.options.FtpOverrideRetryDefaults;
import jenkins.plugins.publish_over_ftp.options.FtpPluginDefaults;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;

/**
 * JCasC configurator for {@link FtpOverrideRetryDefaults}. Gives an omitted {@code retries} or {@code retryDelay} the
 * plugin default. For a missing {@code retryDelay} JCasC would otherwise pass 0, and new jobs would default to
 * retrying with no delay. A negative or unparsable value is rejected.
 */
@Extension(optional = true)
@Restricted(NoExternalUse.class)
public class FtpOverrideRetryDefaultsConfigurator extends DataBoundConfigurator<FtpOverrideRetryDefaults> {

    private static final String RETRIES = "retries";
    private static final String RETRY_DELAY = "retryDelay";

    public FtpOverrideRetryDefaultsConfigurator() {
        super(FtpOverrideRetryDefaults.class);
    }

    @Override
    protected FtpOverrideRetryDefaults instance(final Mapping mapping, final ConfigurationContext context)
            throws ConfiguratorException {
        YamlValues.requireInteger(this, mapping, context, RETRIES, 0, Integer.MAX_VALUE);
        YamlValues.requireInteger(this, mapping, context, RETRY_DELAY, 0, Long.MAX_VALUE);
        final RetryOptions pluginDefaults = FtpPluginDefaults.GLOBAL_DEFAULTS;
        Mapping withDefaults = YamlValues.withDefault(mapping, RETRIES, pluginDefaults.getRetries());
        withDefaults = YamlValues.withDefault(withDefaults, RETRY_DELAY, pluginDefaults.getRetryDelay());
        return super.instance(withDefaults, context);
    }
}
