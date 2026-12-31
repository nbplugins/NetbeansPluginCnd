/*
 * Copyright 2026 nbplugins contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.nbplugins.cnd.nbm.installer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import org.openide.modules.ModuleInfo;
import org.openide.modules.Modules;

/**
 * Adds this plugin to the friend lists of NetBeans modules that open their API to
 * listed modules only. The debugger needs the terminal API and the formatting
 * settings need the options API; the lists name the original CND modules, not this
 * plugin. An implementation dependency cannot be used
 * instead: the implementation version of these modules differs in every IDE build.
 *
 * <p>This changes the internal state of the NetBeans module system through
 * reflection. The technique is the one of {@code Yenta} by Jesse Glick.
 */
final class FriendAccess {

    private FriendAccess() {
    }

    /**
     * Makes the module owning {@code member} a friend of the given modules.
     * Has to be called before the first class of these modules is requested.
     *
     * @param member a class of the module which needs the access
     * @param codeNameBases the modules to get access to
     * @throws ReflectiveOperationException if the module system is not as expected
     */
    static void befriend(Class<?> member, String... codeNameBases) throws ReflectiveOperationException {
        ModuleInfo self = Modules.getDefault().ownerOf(member);
        if (self == null) {
            throw new IllegalStateException("No module owns " + member);
        }
        Object manager = self.getClass().getMethod("getManager").invoke(self);
        Method get = manager.getClass().getMethod("get", String.class);
        ClassLoader system = manager.getClass().getClassLoader();
        Method data = Class.forName("org.netbeans.Module", true, system).getDeclaredMethod("data");
        data.setAccessible(true);
        Field friendNames = Class.forName("org.netbeans.ModuleData", true, system).getDeclaredField("friendNames");
        friendNames.setAccessible(true);

        for (String codeNameBase : codeNameBases) {
            Object module = get.invoke(manager, codeNameBase);
            if (module == null) {
                throw new IllegalStateException("No such module: " + codeNameBase);
            }
            Set<?> names = (Set<?>) friendNames.get(data.invoke(module));
            // null means that the module has no friend restriction
            if (names != null) {
                // The set is changed in place: replacing the value of the final field
                // is going to be forbidden by Java. An unmodifiable set fails here.
                @SuppressWarnings("unchecked")
                Set<Object> friends = (Set<Object>) names;
                friends.add(self.getCodeNameBase());
            }
        }
    }
}
