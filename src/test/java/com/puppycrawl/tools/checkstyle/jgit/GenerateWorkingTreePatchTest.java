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

package com.puppycrawl.tools.checkstyle.jgit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.patch.FileHeader;
import org.eclipse.jgit.patch.Patch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class GenerateWorkingTreePatchTest {

    @Test
    public void testLocalChanges(@TempDir Path repo) throws Exception {
        final Path source = Files.createDirectory(repo.resolve("src"));
        final Path tracked = source.resolve("Tracked.java");
        try (Git git = Git.init().setDirectory(repo.toFile()).call()) {
            Files.writeString(repo.resolve(".gitignore"), "Ignored.java\n");
            Files.writeString(tracked, "base\n");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("base").call();
            Files.writeString(tracked, "base\ncommitted\n");
            git.commit().setAll(true).setMessage("latest").call();
            Files.writeString(tracked, "base\ncommitted\nstaged\n");
            git.add().addFilepattern("src/Tracked.java").call();
            Files.writeString(tracked, "base\ncommitted\nstaged\nlocal\n");
            Files.writeString(source.resolve("New File.java"), "first\nlast");
            Files.writeString(source.resolve("Ignored.java"), "ignored");
            Files.writeString(repo.resolve("Scratch.java"), "unrelated");

            final Path index = repo.resolve(".git/index");
            final byte[] original = Files.readAllBytes(index);
            final String branch = git.getRepository().getFullBranch();
            final Path example = Path.of("examples/GenerateWorkingTreePatch.java").toAbsolutePath();
            final Process process = new ProcessBuilder("java", example.toString(),
                    "HEAD~1", ":(glob)src/**/*.java")
                    .directory(repo.toFile()).inheritIO().start();
            assertEquals(0, process.waitFor(), "Patch generation failed");
            assertArrayEquals(original, Files.readAllBytes(index), "Index changed");
            assertEquals(branch, git.getRepository().getFullBranch(), "Branch changed");

            assertPatch(repo.resolve("target/show.patch"));
        }
    }

    private static void assertPatch(Path path) throws IOException {
        final Patch patch = new Patch();
        try (InputStream input = Files.newInputStream(path)) {
            patch.parse(input);
        }
        assertTrue(patch.getErrors().isEmpty(), "Invalid patch");
        final List<? extends FileHeader> files = patch.getFiles();
        assertEquals(List.of("src/Tracked.java", "src/New File.java"),
                files.stream().map(FileHeader::getNewPath).toList(), "Unexpected paths");
        assertEquals(3, files.get(0).toEditList().get(0).getLengthB(), "Tracked additions");
        assertEquals(2, files.get(1).toEditList().get(0).getLengthB(), "New file lines");
    }

}
