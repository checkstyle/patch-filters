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

package com.github.checkstyle.generatepatchfile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeneratePatchFileTest {

    @Test
    void testWritePatch(@TempDir Path directory) throws Exception {
        final Path input = directory.resolve("input.txt");
        final Path patch = directory.resolve("patch.txt");
        try (Git git = Git.init().setDirectory(directory.toFile()).call()) {
            Files.writeString(input, "before\n");
            git.add().addFilepattern("input.txt").call();
            final RevCommit base = git.commit().setMessage("base")
                    .setCommitter("Test", "test@example.org").call();
            Files.writeString(input, "after\n");
            final RevCommit target = git.commit().setAll(true).setMessage("target")
                    .setCommitter("Test", "test@example.org").call();

            GeneratePatchFile.writePatch(git.getRepository(), base, target, patch);
            final Path moved = Files.move(patch, directory.resolve("moved.patch"));
            assertTrue(Files.readString(moved).contains("-before\n+after\n"),
                    "Patch should describe the change from base to target");

            GeneratePatchFile.writePatch(git.getRepository(), target, target, moved);
            assertEquals(0, Files.size(moved), "Identical trees should produce an empty patch");
        }
    }

}
