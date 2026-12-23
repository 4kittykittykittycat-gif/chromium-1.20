/*
 *  Copyright 2014 Alexey Andreev.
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
package org.teavm.classlib.java.lang;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Chromium: every thread keeps its own values, as in Java, and they are gone together with the thread. TeaVM kept them here in a
 * map with weak keys that nothing tidied up: the game starts a new thread for nearly every piece of background work, and
 * for each of them the values (caches of 100 KB) stayed for ever.
 */
public class TThreadLocal<T> extends TObject {
    private boolean initialized;
    private T value;

    public TThreadLocal() {
        super();
    }

    protected T initialValue() {
        return null;
    }

    @SuppressWarnings("unchecked")
    public T get() {
        if (isInMainThread()) {
            if (!initialized) {
                value = initialValue();
                initialized = true;
            }
            return value;
        }
        var values = values();
        var found = values.get(this);
        if (found == null) {
            T made = initialValue();
            values.put(this, made == null ? NULL : made);
            return made;
        }
        return found == NULL ? null : (T) found;
    }

    public void set(T value) {
        if (isInMainThread()) {
            initialized = true;
            this.value = value;
        } else {
            values().put(this, value == null ? NULL : value);
        }
    }

    public void remove() {
        if (isInMainThread()) {
            initialized = false;
            value = null;
        } else {
            values().remove(this);
        }
    }

    public static <S> TThreadLocal<S> withInitial(Supplier<? extends S> supplier) {
        return new TThreadLocal<>() {
            @Override
            protected S initialValue() {
                return supplier.get();
            }
        };
    }

    private static final class Values {
        final Map<Object, Object> map = new IdentityHashMap<>();
    }

    /** In the thread's own field, which TeaVM empties when the thread ends. */
    private static Map<Object, Object> values() {
        var thread = TThread.currentThread();
        if (!(thread.key instanceof Values)) {
            thread.key = new Values();
        }
        return ((Values) thread.key).map;
    }

    private static boolean isInMainThread() {
        return TThread.currentThread() == TThread.getMainThread();
    }

    private static final Object NULL = new Object();
}
