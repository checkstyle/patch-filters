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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrFilterInputStreamTest {

    @Test
    void testCloseDelegatesToWrappedStream() throws IOException {
        final AtomicBoolean closed = new AtomicBoolean();
        final InputStream wrapped = new ByteArrayInputStream(
                "a\r\nb".getBytes(StandardCharsets.UTF_8)) {
            @Override
            public void close() throws IOException {
                closed.set(true);
                super.close();
            }
        };

        final String content;
        try (InputStream stream = new CrFilterInputStream(wrapped)) {
            content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertEquals("a\nb", content, "CR bytes should be stripped");
        assertTrue(closed.get(), "Closing CrFilterInputStream should close the wrapped stream");
    }

    @Test
    void testSuppressionPatchFilterReleasesPatchFileHandle(@TempDir Path directory)
            throws Exception {
        final Path patchFile = directory.resolve("empty.patch");
        Files.writeString(patchFile, "");

        final SuppressionPatchFilter filter = new SuppressionPatchFilter();
        filter.setFile(patchFile.toString());
        filter.finishLocalSetup();

        Files.delete(patchFile);
        assertTrue(Files.notExists(patchFile), "Patch file should be deletable after loading");
    }

    @Test
    void testSuppressionJavaPatchFilterReleasesPatchFileHandle(@TempDir Path directory)
            throws Exception {
        final Path patchFile = directory.resolve("empty.patch");
        Files.writeString(patchFile, "");

        final SuppressionJavaPatchFilter filter = new SuppressionJavaPatchFilter();
        filter.setFile(patchFile.toString());
        filter.finishLocalSetup();

        Files.delete(patchFile);
        assertTrue(Files.notExists(patchFile), "Patch file should be deletable after loading");
    }

}
