///////////////////////////////////////////////////////////////////////////////////////////////
// checkstyle: Checks Java source code and other text files for adherence to a set of rules.
// Copyright (C) 2001-2026 the original author or authors.
//
// This library is free software; you can redistribute it and/or
// modify it under the terms of the GNU Lesser General Public
// License as published by the Free Software Foundation; either
// version 2.1 of the License, or (at your option) any later version.
//
// This library is distributed in the hope that it will be useful,
// but WITHOUT ANY WARRANTY; without even the implied warranty of
// MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
// Lesser General Public License for more details.
//
// You should have received a copy of the GNU Lesser General Public
// License along with this library; if not, write to the Free Software
// Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA  02111-1307  USA
///////////////////////////////////////////////////////////////////////////////////////////////

package com.puppycrawl.tools.checkstyle.filters;

import java.io.IOException;
import java.io.InputStream;

/**
 * This is a custom input stream that filters CR ({@code \r}) from the
 * inputstream by skipping over it.
 */
public final class CrFilterInputStream extends InputStream {

    /** The wrapped input stream. */
    private InputStream wrapper;

    /**
     * Default constructor.
     *
     * @param input The input stream to wrap.
     */
    public CrFilterInputStream(InputStream input) {
        this.wrapper = input;
    }

    /**
     * Reads the next byte of data from the wrapped input stream,
     * skipping over any carriage return ({@code \r}) characters.
     * This normalizes Windows-style CRLF line endings in patch files
     * to Unix-style LF endings before JGit parses them.
     *
     * @return the next byte of data that is not a carriage return,
     *         or {@code -1} if the end of the stream is reached.
     * @throws IOException if an I/O error occurs.
     */
    @Override
    public int read() throws IOException {
        int value = wrapper.read();

        while (value == '\r') {
            value = wrapper.read();
        }

        return value;
    }

    @Override
    public void close() throws IOException {
        wrapper.close();
    }

}
