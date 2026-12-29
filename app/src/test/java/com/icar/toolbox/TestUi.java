package com.icar.toolbox;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;

/** 测试里定位免责声明弹层控件的小工具。 */
final class TestUi {

    private TestUi() {
    }

    static Dialog latestDialog() {
        List<Dialog> dialogs = ShadowDialog.getShownDialogs();
        return dialogs.isEmpty() ? null : dialogs.get(dialogs.size() - 1);
    }

    static EditText findEditText(View root) {
        if (root instanceof EditText) return (EditText) root;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                EditText found = findEditText(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    static Ui.NeuButton findButton(View root, String label) {
        if (root instanceof Ui.NeuButton) {
            CharSequence text = ((TextView) root).getText();
            if (text != null && label.equals(text.toString())) return (Ui.NeuButton) root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                Ui.NeuButton found = findButton(g.getChildAt(i), label);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** 找到免责声明弹层，输入「我同意」并点击进入（用于非本轮测试的正常页面截图）。 */
    static void acceptGate(Activity activity) {
        Dialog dialog = latestDialog();
        if (dialog == null || !dialog.isShowing()) return;
        View root = dialog.getWindow().getDecorView();
        EditText input = findEditText(root);
        Ui.NeuButton enter = findButton(root, "进 入");
        if (input == null || enter == null) return;
        input.setText("我同意");
        ShadowLooper.idleMainLooper();
        enter.performClick();
        ShadowLooper.idleMainLooper();
    }
}
