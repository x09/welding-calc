package ru.x09.weldingcalc;

import android.os.Bundle;

public final class AboutActivity extends ScreenActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        screen(getString(R.string.about));
        page.addView(text("welding-calc", 24, ACCENT, true));
        String version;
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { version = "—"; }
        page.addView(text(getString(R.string.app_version, version), 16, MUTED, false));
        gap(16);
        page.addView(text(getString(R.string.about_description), 15, INK, false));
        gap(24);
        page.addView(text(getString(R.string.method), 22, INK, true));
        gap(12);
        page.addView(text(getString(R.string.method_text), 14, MUTED, false));
        gap(24);
        page.addView(text(getString(R.string.sources), 22, INK, true));
        gap(12);
        page.addView(button(getString(R.string.mma_source), false, () -> openUrl(ProjectInfo.MMA_SOURCE)));
        gap(10);
        page.addView(button(getString(R.string.mag_source), false, () -> openUrl(ProjectInfo.MAG_SOURCE)));
        gap(16);
        page.addView(text(getString(R.string.table_audit), 13, MUTED, false));
        gap(24);
        page.addView(button(getString(R.string.project), false, () -> openUrl(ProjectInfo.PROJECT)));
        gap(10);
        page.addView(button(getString(R.string.report_issue), false, () -> openUrl(ProjectInfo.PROJECT + "/issues/new")));
    }
}
