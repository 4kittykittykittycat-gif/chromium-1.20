/*
 *  Copyright 2025 Alexey Andreev.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.teavm.classlib.java.nio.file.impl;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.teavm.classlib.java.net.TURI;
import org.teavm.classlib.java.nio.file.TLinkOption;
import org.teavm.classlib.java.nio.file.TPath;

/**
 * Eaglercraft Online: written again, with the rules of Java on Linux. In TeaVM's own, a path wasn't equal to itself, had no
 * iterator, and names, subpaths, relative and empty paths came out wrong.
 */
public class TDefaultPath implements TPath {
    private final TDefaultFileSystem fs;
    public final String pathString;
    private String[] names;

    public TDefaultPath(TDefaultFileSystem fs, String pathString) {
        this.fs = fs;
        this.pathString = pathString;
    }

    /** The names without the root. The empty path has one empty name, the root has none. */
    private String[] names() {
        if (names == null) {
            var list = new ArrayList<String>();
            var start = isAbsolute() ? 1 : 0;
            while (start <= pathString.length()) {
                var end = pathString.indexOf('/', start);
                if (end < 0) {
                    end = pathString.length();
                }
                if (end > start || pathString.isEmpty()) {
                    list.add(pathString.substring(start, end));
                }
                start = end + 1;
            }
            names = list.toArray(new String[0]);
        }
        return names;
    }

    private TDefaultPath join(boolean absolute, List<String> parts) {
        return new TDefaultPath(fs, (absolute ? "/" : "") + String.join("/", parts));
    }

    @Override
    public TDefaultFileSystem getFileSystem() {
        return fs;
    }

    @Override
    public boolean isAbsolute() {
        return pathString.startsWith("/");
    }

    @Override
    public TDefaultPath getRoot() {
        return isAbsolute() ? new TDefaultPath(fs, "/") : null;
    }

    @Override
    public TDefaultPath getFileName() {
        if (pathString.equals("/")) {
            return null;
        }
        var index = pathString.lastIndexOf('/');
        return index >= 0 ? new TDefaultPath(fs, pathString.substring(index + 1)) : this;
    }

    @Override
    public TDefaultPath getParent() {
        var index = pathString.lastIndexOf('/');
        if (index < 0 || pathString.length() == 1) {
            return null;
        }
        return new TDefaultPath(fs, index == 0 ? "/" : pathString.substring(0, index));
    }

    @Override
    public int getNameCount() {
        return names().length;
    }

    @Override
    public TPath getName(int index) {
        if (index < 0 || index >= names().length) {
            throw new IllegalArgumentException();
        }
        return new TDefaultPath(fs, names()[index]);
    }

    @Override
    public TPath subpath(int beginIndex, int endIndex) {
        if (beginIndex < 0 || beginIndex >= endIndex || endIndex > names().length) {
            throw new IllegalArgumentException();
        }
        var parts = new ArrayList<String>();
        for (var i = beginIndex; i < endIndex; ++i) {
            parts.add(names()[i]);
        }
        return join(false, parts);
    }

    @Override
    public boolean startsWith(TPath other) {
        if (!(other instanceof TDefaultPath)) {
            return false;
        }
        var o = (TDefaultPath) other;
        if (o.isAbsolute() != isAbsolute() || o.names().length > names().length
                || o.pathString.isEmpty() != pathString.isEmpty()) {
            return false;
        }
        for (var i = 0; i < o.names().length; ++i) {
            if (!o.names()[i].equals(names()[i])) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean endsWith(TPath other) {
        if (!(other instanceof TDefaultPath)) {
            return false;
        }
        var o = (TDefaultPath) other;
        if (o.isAbsolute()) {
            return o.pathString.equals(pathString);
        }
        var shift = names().length - o.names().length;
        if (shift < 0 || o.pathString.isEmpty() != pathString.isEmpty()) {
            return false;
        }
        for (var i = 0; i < o.names().length; ++i) {
            if (!o.names()[i].equals(names()[shift + i])) {
                return false;
            }
        }
        return true;
    }

    @Override
    public TDefaultPath normalize() {
        var parts = new ArrayList<String>();
        for (var name : names()) {
            if (name.equals("..")) {
                if (!parts.isEmpty() && !parts.get(parts.size() - 1).equals("..")) {
                    parts.remove(parts.size() - 1);
                } else if (!isAbsolute()) {
                    parts.add(name);
                }
            } else if (!name.equals(".") && !name.isEmpty()) {
                parts.add(name);
            }
        }
        return join(isAbsolute(), parts);
    }

    @Override
    public TPath resolve(TPath other) {
        if (other.isAbsolute() || pathString.isEmpty()) {
            return other;
        }
        var o = other.toString();
        if (o.isEmpty()) {
            return this;
        }
        return new TDefaultPath(fs, pathString.endsWith("/") ? pathString + o : pathString + "/" + o);
    }

    @Override
    public TDefaultPath relativize(TPath other) {
        if (isAbsolute() != other.isAbsolute()) {
            throw new IllegalArgumentException("'other' is different type of Path");
        }
        var o = (TDefaultPath) other;
        if (pathString.isEmpty()) {
            return o;
        }
        var theirs = o.pathString.isEmpty() ? new String[0] : o.names();
        var same = 0;
        while (same < names().length && same < theirs.length && names()[same].equals(theirs[same])) {
            ++same;
        }
        var parts = new ArrayList<String>();
        for (var i = same; i < names().length; ++i) {
            parts.add("..");
        }
        for (var i = same; i < theirs.length; ++i) {
            parts.add(theirs[i]);
        }
        return join(false, parts);
    }

    @Override
    public TDefaultPath toAbsolutePath() {
        return isAbsolute() ? this : new TDefaultPath(fs, toAbsolutePathString());
    }

    private String toAbsolutePathString() {
        if (isAbsolute()) {
            return pathString;
        }
        var userdir = fs.vfs.getUserDir();
        if (pathString.isEmpty()) {
            return userdir;
        }
        return userdir.endsWith("/") ? userdir + pathString : userdir + "/" + pathString;
    }

    @Override
    public TURI toUri() {
        return new TURI("file", null, toAbsolutePathString(), null, null);
    }

    @Override
    public TPath toRealPath(TLinkOption... options) throws IOException {
        var pathString = toAbsolutePath().normalize().pathString;
        return new TDefaultPath(fs, fs.vfs.canonicalize(pathString));
    }

    @Override
    public int compareTo(TPath o) {
        return pathString.compareTo(((TDefaultPath) o).pathString);
    }

    @Override
    public Iterator<TPath> iterator() {
        var list = new ArrayList<TPath>();
        for (var name : names()) {
            list.add(new TDefaultPath(fs, name));
        }
        return list.iterator();
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof TDefaultPath && ((TDefaultPath) obj).fs == fs
                && ((TDefaultPath) obj).pathString.equals(pathString);
    }

    @Override
    public int hashCode() {
        return pathString.hashCode();
    }

    @Override
    public String toString() {
        return pathString;
    }
}
