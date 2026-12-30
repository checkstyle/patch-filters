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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.eclipse.jgit.diff.Edit;
import org.eclipse.jgit.diff.EditList;
import org.eclipse.jgit.patch.FileHeader;
import org.eclipse.jgit.patch.HunkHeader;

/**
 * A utils class to help load patch file.
 */
public class LoadPatchFileUtils {

    /**
     * FileHeader to load.
     */
    private final FileHeader fileHeader;

    /**
     * Strategy that used.
     */
    private final Strategy strategy;

    /**
     * Init LoadPatchFileUtils.
     *
     * @param fileHeaderValue FileHeader
     * @param strategyValue String
     */
    public LoadPatchFileUtils(FileHeader fileHeaderValue, Strategy strategyValue) {
        this.fileHeader = fileHeaderValue;
        this.strategy = strategyValue;
    }

    /**
     * Get file name from FileHeader.
     *
     * @return String fileName
     */
    public String getFileName() {
        return fileHeader.getNewPath();
    }

    /**
     * Get LineRange list from FileHeader.
     *
     * @return List
     */
    public List<List<Integer>> getLineRangeList() {
        final List<List<Integer>> lineRangeList = new ArrayList<>();
        if (!"RENAME".equals(fileHeader.getChangeType().name())) {
            for (HunkHeader hunkHeader : fileHeader.getHunks()) {
                final EditList edits = hunkHeader.toEditList();
                for (Edit edit : edits) {
                    addSingleLineRange(lineRangeList, edit);
                }
            }
        }
        return lineRangeList;
    }

    /**
     * Adds a single line range to the list based on the edit type and strategy.
     *
     * @param lineRangeList the list to add the line range to
     * @param edit the edit to process
     */
    private void addSingleLineRange(List<List<Integer>> lineRangeList,
                                    Edit edit) {
        if (Strategy.NEWLINE == strategy) {
            final List<Integer> lineRange = getLineRange(edit,
                    Arrays.asList(Edit.Type.INSERT));
            if (lineRange != null) {
                lineRangeList.add(lineRange);
            }
        }
        else if (Strategy.PATCHEDLINE == strategy) {
            final List<Integer> lineRange = getLineRange(edit,
                    Arrays.asList(Edit.Type.INSERT, Edit.Type.REPLACE));
            if (lineRange != null) {
                lineRangeList.add(lineRange);
            }
        }
        else {
            final List<Integer> lineRange = getLineRange(edit,
                    Arrays.asList(Edit.Type.INSERT, Edit.Type.REPLACE,
                            Edit.Type.DELETE));
            if (lineRange != null) {
                lineRangeList.add(lineRange);
            }
        }
    }

    /**
     * Gets the line range from an edit if it matches the specified types.
     *
     * @param edit the edit to process
     * @param typeList the list of edit types to match
     * @return the line range as a list of two integers, or null if type doesn't match
     */
    private static List<Integer> getLineRange(Edit edit,
                                              List<Edit.Type> typeList) {
        List<Integer> lineRange = null;
        if (typeList.contains(edit.getType())) {
            lineRange = new ArrayList<>();
            lineRange.add(edit.getBeginB());
            lineRange.add(edit.getEndB());
        }
        return lineRange;
    }

}
