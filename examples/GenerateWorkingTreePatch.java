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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class GenerateWorkingTreePatch {
    private GenerateWorkingTreePatch() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length < 2) {
            throw new IllegalArgumentException("Expected a base revision and Git pathspecs");
        }
        final List<String> paths = List.of(args).subList(1, args.length);
        final ByteArrayOutputStream files = new ByteArrayOutputStream();
        git(files, List.of("ls-files", "--cached", "--"), List.of("target/show.patch"));
        if (files.size() != 0) {
            throw new IOException("Refusing to overwrite tracked target/show.patch");
        }
        git(files, List.of("ls-files", "--others", "--exclude-standard", "-z", "--"), paths);

        final Path directory = Files.createDirectories(Path.of("target"));
        final Path patch = Files.createTempFile(directory, "show-", ".patch");
        try {
            try (OutputStream output = Files.newOutputStream(patch)) {
                diff(output, List.of("--diff-filter=d", "--no-renames", "--end-of-options",
                        args[0], "--"), paths);
                for (String file : files.toString(StandardCharsets.UTF_8).split("\0")) {
                    if (!file.isEmpty() && Files.isRegularFile(Path.of(file),
                            LinkOption.NOFOLLOW_LINKS)) {
                        diff(output, List.of("--no-index", "--", "/dev/null"), List.of(file));
                    }
                }
            }
            Files.move(patch, directory.resolve("show.patch"), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        }
        finally {
            Files.deleteIfExists(patch);
        }
    }

    private static void diff(OutputStream output, List<String> options, List<String> paths)
            throws IOException, InterruptedException {
        final List<String> arguments = new ArrayList<>(List.of("diff", "--no-color",
                "--no-ext-diff", "--no-textconv", "--src-prefix=a/", "--dst-prefix=b/"));
        arguments.addAll(options);
        git(output, arguments, paths);
    }

    private static void git(OutputStream output, List<String> arguments, List<String> paths)
            throws IOException, InterruptedException {
        final List<String> command = new ArrayList<>(List.of("git", "--no-optional-locks"));
        command.addAll(arguments);
        command.addAll(paths);
        final Process process = new ProcessBuilder(command)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (var input = process.getInputStream()) {
            input.transferTo(output);
        }
        final int status = process.waitFor();
        // git diff --no-index returns 1 when the files differ.
        if (status != 0 && !(status == 1 && arguments.contains("--no-index"))) {
            throw new IOException(arguments.getFirst() + " exited with status " + status);
        }
    }
}
