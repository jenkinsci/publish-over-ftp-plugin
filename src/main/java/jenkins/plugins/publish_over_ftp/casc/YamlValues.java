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

import io.jenkins.plugins.casc.ConfigurationContext;
import io.jenkins.plugins.casc.Configurator;
import io.jenkins.plugins.casc.ConfiguratorException;
import io.jenkins.plugins.casc.model.CNode;
import io.jenkins.plugins.casc.model.Mapping;
import java.util.Locale;
import java.util.Set;

/**
 * Checks and fills in YAML attributes before JCasC binds them to constructor parameters. For an omitted parameter
 * JCasC passes 0, false or {@code null}, which is not always the default that the configuration form submits. It also
 * binds a number or a boolean that it cannot parse as 0 or false without reporting it.
 */
final class YamlValues {

    // every spelling that JCasC binds as a boolean; it binds anything else as false
    private static final Set<String> BOOLEANS = Set.of("true", "yes", "y", "on", "1", "false", "no", "n", "off", "0");

    private YamlValues() {}

    /**
     * Returns the mapping to construct an object from: the given one, with {@code defaultValue} added under
     * {@code key} if the YAML has no value for that key. A value given in the YAML is kept, including an explicit 0.
     * JCasC also leaves out a key that is listed without a value, or with a decimal number as its value.
     */
    static Mapping withDefault(final Mapping mapping, final String key, final Number defaultValue) {
        if (mapping.get(key) != null) {
            return mapping;
        }
        // JCasC passes the shared Mapping.EMPTY constant for an absent node, so that one must not be added to
        final Mapping target = mapping == Mapping.EMPTY ? new Mapping() : mapping;
        target.put(key, defaultValue);
        return target;
    }

    /**
     * Rejects a value under {@code key} that is not a whole number from {@code min} to {@code max}. A key without a
     * value is left for {@link #withDefault(Mapping, String, Number)}.
     */
    static void requireInteger(
            final Configurator<?> configurator,
            final Mapping mapping,
            final ConfigurationContext context,
            final String key,
            final long min,
            final long max)
            throws ConfiguratorException {
        final CNode node = mapping.get(key);
        if (node == null) {
            return;
        }
        try {
            final long value = Long.parseLong(resolve(node, context).trim());
            if (value >= min && value <= max) {
                return;
            }
        } catch (NumberFormatException e) {
            // reported below, together with a number that is out of range
        }
        throw new ConfiguratorException(
                configurator,
                "'" + key + "' must be a whole number from " + min + " to " + max + ", but is '" + node + "'");
    }

    /**
     * Rejects a value under {@code key} that JCasC does not read as a boolean.
     */
    static void requireBoolean(
            final Configurator<?> configurator,
            final Mapping mapping,
            final ConfigurationContext context,
            final String key)
            throws ConfiguratorException {
        final CNode node = mapping.get(key);
        if (node != null && !BOOLEANS.contains(resolve(node, context).toLowerCase(Locale.ROOT))) {
            throw new ConfiguratorException(configurator, "'" + key + "' must be true or false, but is '" + node + "'");
        }
    }

    /**
     * Returns the text of a scalar as JCasC binds it, with secret source references such as {@code ${NAME}} resolved.
     */
    static String resolve(final CNode node, final ConfigurationContext context) throws ConfiguratorException {
        return context.getSecretSourceResolver().resolve(node.asScalar().toString());
    }
}
