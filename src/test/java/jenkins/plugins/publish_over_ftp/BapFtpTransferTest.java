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
import static org.junit.jupiter.api.Assertions.assertNull;

import jenkins.plugins.publish_over_ftp.options.FtpOverrideTransferDefaults;
import org.junit.jupiter.api.Test;

class BapFtpTransferTest {

    @Test
    void shouldTreatEmptyPatternSeparatorAsUnset() {
        // null makes the file finder use its default; an empty separator would split the patterns per character
        assertNull(transfer("").getPatternSeparator());
        assertNull(transfer(null).getPatternSeparator());
        assertEquals("[;]+", transfer("[;]+").getPatternSeparator());
    }

    @Test
    void shouldServeDefaultPatternSeparatorWhenTheOverrideHasNone() {
        assertEquals("[, ]+", transferDefaults(null).getPatternSeparator());
        assertEquals("[, ]+", transferDefaults("").getPatternSeparator());
        assertEquals("[;]+", transferDefaults("[;]+").getPatternSeparator());
    }

    private static BapFtpTransfer transfer(final String patternSeparator) {
        return new BapFtpTransfer(
                "target/*.zip", null, "", "target", false, false, false, false, false, false, patternSeparator);
    }

    private static FtpOverrideTransferDefaults transferDefaults(final String patternSeparator) {
        return new FtpOverrideTransferDefaults(
                "target/*.zip", null, "target", "", false, false, false, false, false, false, patternSeparator);
    }
}
