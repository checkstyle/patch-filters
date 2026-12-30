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

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.eclipse.jgit.patch.FileHeader;
import org.eclipse.jgit.patch.Patch;

import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AutomaticBean;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;
import com.puppycrawl.tools.checkstyle.api.ExternalResourceHolder;
import com.puppycrawl.tools.checkstyle.api.Filter;
import com.puppycrawl.tools.checkstyle.utils.FilterUtil;

/**
 * Filter {@code SuppressionPatchFilter} rejects audit events for Check
 * violations according to a patch file.
 *
 * @since 8.34
 */
public final class SuppressionPatchFilter extends AutomaticBean
        implements Filter, ExternalResourceHolder {

    /**
     * To split never Suppressed Checks and Ids's string.
     */
    private static final String COMMA = ",";

    /**
     * Specify the location of the patch file.
     */
    private String file;

    /**
     * Control what to do when the file is not existing. If {@code optional} is
     * set to {@code false} the file must exist, or else it ends with error.
     * On the other hand if optional is {@code true} and file is not found,
     * the filter accept all audit events.
     */
    private boolean optional;

    /**
     * Control if only consider added lines in file.
     */
    private Strategy strategy = Strategy.NEWLINE;

    /**
     * Set has user defined Checks to never suppress if files are referenced
     * in patch. This property is useful for Checks that place violation on
     * whole file oron not all (first/last) occurrence of cause/violated code.
     * Example: Translation, UniqueProperty, RegexpMultiline.
     */
    private Set<String> neverSuppressedChecks;

    /**
     * Set of individual suppresses.
     */
    private PatchFilterSet filters = new PatchFilterSet();

    /**
     * Constructs a new {@code SuppressionPatchFilter}.
     */
    public SuppressionPatchFilter() {
        // default constructor
    }

    /**
     * Setter to specify the location of the patch file.
     *
     * @param fileName name of the patch file.
     * @since 8.34
     */
    public void setFile(String fileName) {
        file = fileName;
    }

    /**
     * Setter to control if only consider added lines in file.
     *
     * @param strategyName tells if only consider added lines is add, should be added or changed.
     * @since 8.34
     */
    public void setStrategy(String strategyName) {
        this.strategy = Strategy.valueOf(strategyName.toUpperCase());
    }

    /**
     * Setter to set has user defined list of Checks to NEVER suppress if files are touched.
     *
     * @param neverSuppressedChecksValue string has user defined Checks to never suppress if files
     *                              are touched, split by comma
     * @since 8.34
     */
    public void setNeverSuppressedChecks(String neverSuppressedChecksValue) {
        final String[] checksArray = neverSuppressedChecksValue.split(COMMA);
        this.neverSuppressedChecks = new HashSet<>(Arrays.asList(checksArray));
    }

    /**
     * Setter to control what to do when the file is not existing.
     * If {@code optional} is set to {@code false} the file must exist, or else
     * it ends with error. On the other hand if optional is {@code true}
     * and file is not found, the filter accept all audit events.
     *
     * @param optionalValue tells if config file existence is optional.
     * @since 8.34
     */
    public void setOptional(boolean optionalValue) {
        this.optional = optionalValue;
    }

    @Override
    public boolean accept(AuditEvent event) {
        return filters.accept(event);
    }

    /**
     * To finish the part of this component's setup.
     *
     * @throws CheckstyleException if there is a configuration error.
     */
    @Override
    public void finishLocalSetup() throws CheckstyleException {
        if (file != null) {
            if (optional) {
                if (FilterUtil.isFileExists(file)) {
                    loadPatchFile();
                }
                else {
                    filters = new PatchFilterSet();
                }
            }
            else {
                loadPatchFile();
            }
        }
    }

    /**
     * Loads and parses the patch file to create filter elements.
     *
     * @throws CheckstyleException if patch file cannot be loaded or parsed
     */
    private void loadPatchFile() throws CheckstyleException {
        try (InputStream is = new CrFilterInputStream(new FileInputStream(file))) {
            final Patch patch = new Patch();
            patch.parse(is);
            final List<? extends FileHeader> fileHeaders = patch.getFiles();
            for (FileHeader fileHeader : fileHeaders) {
                final LoadPatchFileUtils loadPatchFileUtils =
                        new LoadPatchFileUtils(fileHeader, strategy);
                final String fileName =
                        loadPatchFileUtils.getFileName();
                final List<List<Integer>> lineRangeList =
                        loadPatchFileUtils.getLineRangeList();
                final SuppressionPatchFilterElement element =
                        new SuppressionPatchFilterElement(fileName, lineRangeList,
                                neverSuppressedChecks, strategy);
                filters.addFilter(element);
            }
        }
        // -@cs[IllegalCatch] There is no other way to deliver filename that
        // was under processing when a jgit exception occurs.
        catch (Exception exception) {
            throw new CheckstyleException(
                    "an error occurred when loading patch file " + file,
                    exception);
        }
    }

    @Override
    public Set<String> getExternalResourceLocations() {
        return Collections.singleton(file);
    }

}
