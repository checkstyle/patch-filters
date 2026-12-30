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

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;

/**
 * To generate patch file through jgit.
 */
public class GeneratePatchFile {
    /**
     * HEAD.
     */
    private static final String HEAD = "-HEAD~";

    /**
     * PATCH_FILE_FORMAT.
     */
    private static final String PATCH_FILE_FORMAT = "%s-patch-%s-%s.txt";

    /**
     * Git executable.
     */
    private static final String GIT = "git";

    /** Logger for patch generation progress. */
    private static final Logger LOGGER = Logger.getLogger(GeneratePatchFile.class.getName());

    /**
     * MOVE_PATCH_FILE_ERROR_MESSAGE.
     */
    private static final String MOVE_PATCH_FILE_ERROR_MESSAGE =
            "Moving Patch File failed!";

    /**
     * PATCH_TXT.
     */
    private static final String PATCH_TXT = "patch.txt";

    /**
     * Git instance.
     */
    private Git gitClient;

    /**
     * RepoPath of repository that will be checked by checkstyle.
     */
    private final String repoPath;

    /**
     * Repository instance.
     */
    private Repository repository;

    /**
     * Path of checkstyle-tester.
     */
    private final String testerPath;

    /**
     * Path of checkstyle.
     */
    private final String checkstyleRepoPath;

    /**
     * Patch-branch of checkstyle.
     */
    private final String checkstyleBranch;

    /**
     * BaseConfigFile.
     */
    private final File baseConfigFile;

    /**
     * PatchConfigFile.
     */
    private final File patchConfigFile;

    /**
     * Directory name which be store diff reports.
     */
    private final String diffReportDirName;

    /**
     * Init GeneratePatchFile.
     *
     * @param repoPathValue           RepoPath of repository that will be checked
     *                                by checkstyle.
     * @param testerPathValue         Path of checkstyle-tester.
     * @param checkstyleRepoPathValue Path of checkstyle.
     * @param checkstyleBranchValue   Patch-branch of checkstyle.
     * @param baseConfigFileValue     BaseConfigFile.
     * @param patchConfigFileValue    PatchConfigFile.
     */
    public GeneratePatchFile(String repoPathValue, String testerPathValue,
                             String checkstyleRepoPathValue, String checkstyleBranchValue,
                             File baseConfigFileValue, File patchConfigFileValue) {
        this.testerPath = testerPathValue;
        this.checkstyleRepoPath = checkstyleRepoPathValue;
        this.checkstyleBranch = checkstyleBranchValue;
        this.baseConfigFile = baseConfigFileValue;
        this.patchConfigFile = patchConfigFileValue;
        this.repoPath = repoPathValue;
        final File gitDir = new File(repoPathValue, ".git");
        try {
            this.repository = new FileRepositoryBuilder().setGitDir(gitDir)
                    .readEnvironment().findGitDir().build();
            gitClient = new Git(repository);
        }
        catch (IOException exception) {
            exception.printStackTrace();
        }
        diffReportDirName = new File(".").getAbsoluteFile().getParent()
                + "/DiffReport";
    }

    /**
     * To generate patch file through jgit.
     *
     * @param runPatchNum num of patch file between two commits
     * @throws IOException if repository access or report generation fails
     * @throws InterruptedException if a command is interrupted
     * @throws IllegalArgumentException runPatchNum should be greater than 1.
     */
    public void generatePatch(int runPatchNum)
            throws IOException, InterruptedException {
        if (runPatchNum <= 1) {
            throw new IllegalArgumentException(
                    "runPatchNum should be greater than 1");
        }
        final List<RevCommit> commitList = getAllCommits();
        for (int patchNum = 0; patchNum < runPatchNum - 1; patchNum++) {
            generateTwoCommitDiffPatch(commitList.get(patchNum + 1),
                    commitList.get(patchNum));
        }
        generateSummaryIndexHtml();
        checkout(commitList.get(0).getId().getName());
    }

    /**
     * To generate patch file through jgit.
     *
     * @param commits a set of commitIDs
     * @throws IOException if repository access or report generation fails
     * @throws InterruptedException if a command is interrupted
     */
    public void generatePatch(Set<String> commits)
            throws IOException, InterruptedException {
        final List<RevCommit> revisions = getAllCommits();
        for (int revisionNumber = 0; revisionNumber < revisions.size() - 1;
                ++revisionNumber) {
            final RevCommit rev = revisions.get(revisionNumber);
            final String name = rev.getId().getName();
            if (commits.contains(name)) {
                final RevCommit prevRev = revisions.get(revisionNumber + 1);
                generateTwoCommitDiffPatch(prevRev, rev);
            }
        }
        generateSummaryIndexHtml();
        checkout(revisions.get(0).getId().getName());
    }

    /**
     * To generate patch file through git command.
     *
     * @param runPatchNum num of patch file between two commits
     * @param patchFormat choose git command to create patch format
     * @throws IOException if repository access or report generation fails
     * @throws InterruptedException if a command is interrupted
     */
    public void generatePatchWithGitCommand(int runPatchNum, String patchFormat)
            throws IOException, InterruptedException {
        final String headSha = getHeadSha();
        for (int patchNum = 1; patchNum < runPatchNum; patchNum++) {
            generateDiffPatchWithGitCommand(patchNum, patchFormat);
            checkoutWithGitCommand();
        }
        generateSummaryIndexHtml();
        checkout(headSha);
    }

    /**
     * Gets the SHA of the current HEAD commit.
     *
     * @return the HEAD commit SHA
     * @throws IOException if the HEAD file cannot be read or deleted
     * @throws InterruptedException if git is interrupted
     */
    private String getHeadSha() throws IOException, InterruptedException {
        runShellCommand("git rev-parse HEAD > HEAD_SHA");
        final Path path = new File(repoPath, "HEAD_SHA").toPath();
        final String headSha = Files.readAllLines(path).get(0);
        Files.delete(path);
        return headSha;
    }

    /**
     * Retrieves all commits from the repository.
     *
     * @return list of all commits
     * @throws IOException if HEAD or the commit log cannot be read
     */
    private List<RevCommit> getAllCommits() throws IOException {
        final Iterable<RevCommit> commits;
        try {
            commits = gitClient.log().add(repository.resolve("HEAD")).call();
        }
        catch (GitAPIException exception) {
            throw new IOException("Cannot read the commit log", exception);
        }
        final List<RevCommit> commitList = new ArrayList<>();
        for (RevCommit commit : commits) {
            commitList.add(commit);
        }
        LOGGER.info(() -> "Commit num: " + commitList.size());
        return commitList;
    }

    /**
     * Writes the changes between two commits and closes the patch before it is moved.
     *
     * @param repository source repository
     * @param commitOld base commit
     * @param commitNew target commit
     * @param patchFile output path
     * @throws IOException if the diff cannot be written
     */
    static void writePatch(Repository repository, RevCommit commitOld, RevCommit commitNew,
                           Path patchFile) throws IOException {
        try (OutputStream output = Files.newOutputStream(patchFile);
                DiffFormatter formatter = new DiffFormatter(output)) {
            formatter.setRepository(repository);
            formatter.format(commitOld.getTree(), commitNew.getTree());
        }
    }

    /**
     * Generates a diff patch between two commits.
     *
     * @param commitOld the older commit
     * @param commitNew the newer commit
     * @throws InterruptedException if report generation is interrupted
     * @throws IOException if repository access or report generation fails
     */
    private void generateTwoCommitDiffPatch(RevCommit commitOld,
                                            RevCommit commitNew)
            throws IOException, InterruptedException {
        final int commitNameLength = 7;
        final String subDirName = getSimpleRepoName() + "-"
                + commitNew.getName().substring(0, commitNameLength);
        final File destDirFile = createDestDirName(subDirName);
        final boolean succ = destDirFile.mkdirs();
        if (succ) {
            final File patchFile = new File(diffReportDirName, PATCH_TXT);
            writePatch(repository, commitOld, commitNew, patchFile.toPath());

            checkout(commitNew.getName());
            final File reportDir = generate();
            Utils.copyDir(reportDir, destDirFile);

            final String patchFileName = String.format(PATCH_FILE_FORMAT,
                    getSimpleRepoName(),
                    commitOld.getName().substring(0, commitNameLength),
                    commitNew.getName().substring(0, commitNameLength));
            if (!(patchFile.renameTo(new File(destDirFile.getAbsolutePath(),
                    patchFileName)))) {
                throw new IOException(MOVE_PATCH_FILE_ERROR_MESSAGE);
            }
        }
    }

    /**
     * Generates a diff patch using git command.
     *
     * @param headNum the HEAD number
     * @param patchFormat the patch format (show, diff, or format)
     * @throws InterruptedException if a command is interrupted
     * @throws IllegalArgumentException if patchFormat is invalid
     * @throws IOException if repository access or report generation fails
     */
    private void generateDiffPatchWithGitCommand(int headNum, String patchFormat)
            throws IOException, InterruptedException {
        if ("show".equals(patchFormat)) {
            runShellCommand("git show > show.patch");
        }
        else if ("diff".equals(patchFormat)) {
            runShellCommand("git diff HEAD~1 HEAD > show.patch");
        }
        else if ("format".equals(patchFormat)) {
            runShellCommand("git format-patch -1");
        }
        else {
            throw new IllegalArgumentException(
                    "patchFormat should be 'show', 'diff' or 'format'");
        }
        final File repoDir = new File(repoPath);
        final File[] fileList =
                repoDir.listFiles((dir, name) -> name.endsWith(".patch"));
        final String subDirName = getSimpleRepoName() + HEAD + headNum;
        final File destDirFile = createDestDirName(subDirName);
        final boolean succ = destDirFile.mkdirs();
        if (succ) {
            final File patchFile = new File(diffReportDirName, PATCH_TXT);
            if (fileList == null || fileList.length == 0 || !fileList[0].renameTo(patchFile)) {
                throw new IOException(MOVE_PATCH_FILE_ERROR_MESSAGE);
            }
            final File reportDir = generate();
            Utils.copyDir(reportDir, destDirFile);
            final DateFormat format =
                    new SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault());
            final String patchFileName = String.format(PATCH_FILE_FORMAT,
                    getSimpleRepoName(),
                    HEAD + headNum, format.format(new Date()));
            LOGGER.info(destDirFile::getAbsolutePath);
            if (!(patchFile.renameTo(new File(destDirFile.getAbsolutePath(),
                    patchFileName)))) {
                throw new IOException(MOVE_PATCH_FILE_ERROR_MESSAGE);
            }
        }
    }

    /**
     * Runs a shell command in the repository directory.
     *
     * @param command the shell command to execute
     * @throws IOException if the command cannot start
     * @throws InterruptedException if the wait is interrupted
     * @throws IllegalStateException if command returns non-zero exit code
     */
    private void runShellCommand(String command) throws IOException, InterruptedException {
        final List<String> cmds = new ArrayList<>();
        cmds.add("sh");
        cmds.add("-c");
        cmds.add(command);
        final Process process = new ProcessBuilder()
                .directory(new File(repoPath))
                .command(cmds)
                .inheritIO()
                .start();
        final int code = process.waitFor();
        if (code != 0) {
            throw new IllegalStateException(
                    "an error occurred when running " + command);
        }
    }

    /**
     * Creates a destination directory with the given subdirectory name.
     *
     * @param subDirName the subdirectory name
     * @return the created directory file
     * @throws IOException if directory already exists
     */
    private File createDestDirName(String subDirName) throws IOException {
        final File destDirFile = new File(diffReportDirName, subDirName);
        if (destDirFile.exists()) {
            throw new IOException("commit dir exists, please delete");
        }
        return destDirFile;
    }

    /**
     * Checks out HEAD~1 using git command.
     *
     * @throws IOException if git cannot start
     * @throws InterruptedException if the wait is interrupted
     * @throws IllegalStateException if git checkout command fails
     */
    private void checkoutWithGitCommand() throws IOException, InterruptedException {
        final Process process = new ProcessBuilder()
                .directory(new File(repoPath))
                .command(GIT, "checkout", "HEAD~1")
                .inheritIO()
                .start();
        final int code = process.waitFor();
        if (code != 0) {
            throw new IllegalStateException(
                    "an error occurred when running git checkout HEAD~1");
        }
    }

    /**
     * Checks out a specific commit.
     *
     * @param commitName the commit name or SHA to checkout
     * @throws IOException if checkout fails
     */
    private void checkout(String commitName) throws IOException {
        try {
            gitClient.checkout().setName(commitName).call();
        }
        catch (GitAPIException exception) {
            throw new IOException("Cannot check out " + commitName, exception);
        }
    }

    /**
     * Generates Checkstyle reports by running diff.groovy.
     *
     * @return the reports directory
     * @throws InterruptedException if process is interrupted
     * @throws IOException if report directory is invalid
     * @throws IllegalStateException if diff.groovy execution fails
     */
    private File generate()
            throws InterruptedException, IOException {
        final Process process = new ProcessBuilder()
                .directory(new File(testerPath))
                .command(
                        "groovy", "diff.groovy",
                        "-r", checkstyleRepoPath,
                        "-b", "master",
                        "-p", checkstyleBranch,
                        "-bc", baseConfigFile.getAbsolutePath(),
                        "-pc", patchConfigFile.getAbsolutePath(),
                        "-l", "projects-to-test-on.properties"
                )
                .inheritIO()
                .start();
        final int code = process.waitFor();
        if (code != 0) {
            throw new IllegalStateException(
                    "an error occurred when running diff.groovy");
        }
        final File reportDir = new File(testerPath, "reports");
        if (!reportDir.exists() || !reportDir.isDirectory()) {
            throw new IOException(
                    "report does not exist or it is not a directory");
        }
        return reportDir;
    }

    /**
     * Extracts the simple repository name from the repository path.
     *
     * @return the repository name
     */
    private String getSimpleRepoName() {
        final String[] repoPaths = repoPath.split("/");
        return repoPaths[repoPaths.length - 1];
    }

    /**
     * Generates a summary index.html file for all generated reports.
     */
    private void generateSummaryIndexHtml() {
        final File indexFile = new File(diffReportDirName, "index.html");
        try (FileWriter out = new FileWriter(indexFile)) {
            final String brLine = "<br />\n";
            out.write("<html><head>\n");
            out.write("<link rel=\"icon\" "
                    + "href=\"https://checkstyle.org/images/favicon.png\" "
                    + "type=\"image/x-icon\" />\n");
            out.write("<title>Checkstyle Tester Report Diff Summary</title>\n");
            out.write("</head><body>\n<h3><span style=\"color: #ff0000;\">\n");
            out.write("<strong>WARNING: Excludes are ignored by "
                    + "diff.groovy.</strong>\n");
            out.write("</span></h3>\n");

            out.write("<h2>\n");
            out.write("Base branch: master");
            out.write(brLine);
            out.write("Patch branch: " + checkstyleBranch);
            out.write(brLine + brLine);
            final File diffReportDir = new File(diffReportDirName);
            final String[] commitDirNameList = diffReportDir.list(
                    (dir, name) -> !name.endsWith(".html"));
            final String simpleRepoName = getSimpleRepoName();
            if (commitDirNameList != null) {
                for (String commitDirName : commitDirNameList) {
                    final String repoCommitInfo = String.format(
                            "<a href='%s/diff/%s/index.html'>%s-diff</a>%n",
                            commitDirName, simpleRepoName, commitDirName);
                    out.write(repoCommitInfo);
                    out.write(brLine);
                    final File commitDir =
                            new File(diffReportDirName, commitDirName);
                    final String[] patchFileList = commitDir.list(
                            (dir, name) -> name.endsWith(".txt"));
                    final String patchFileInfo = String.format(
                            "<a href='%s/%s'>%s-patch</a>%n",
                            commitDirName, patchFileList[0], commitDirName);
                    out.write(patchFileInfo);
                    out.write(brLine);
                }
            }
            out.write("</h2>\n</body></html>");

        }
        catch (IOException exception) {
            exception.printStackTrace();
        }
    }
}
