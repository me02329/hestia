package io.hestia.tv.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class HomeFocusTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        HomeFocus f = new HomeFocus(320, 36, 1728);
        check(f.atStart() && f.selectedKey() == null);
        check(!f.move(0, 1, false));
        List<String> apps = Arrays.asList("a", "b", "c", "d", "e", "f", "g");
        List<String> inputs = Arrays.asList("hdmi", "settings");
        f.replace(Arrays.asList(apps, inputs));
        check(!f.move(-1, 0, true));
        check(f.move(0, -1, true) && f.onHeadline());
        check(!f.move(1, 0, true));
        check(f.move(0, 1, true) && f.atStart());
        for (int i = 1; i < apps.size(); i++) check(f.move(1, 0, false));
        check(!f.move(1, 0, false) && f.offset(0) == 728);
        check(f.move(0, 1, false) && "settings".equals(f.selectedKey()));
        f.replace(Arrays.asList(inputs, apps));
        check(f.row() == 0 && f.column(0) == 1 && "settings".equals(f.selectedKey()));
        f.replace(Collections.singletonList(apps));
        check(f.atStart() && "a".equals(f.selectedKey()));
        f.move(1, 0, false);
        f.reset();
        check(f.atStart() && f.offset(0) == 0);
        f.replace(Collections.emptyList());
        check(f.selectedKey() == null);
        System.out.println("Home focus checks passed.");
    }
}
