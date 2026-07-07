package com.gaotie;

import com.gaotie.db.Db;
import com.gaotie.ui.AppFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                try {
                    UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
                } catch (Exception ignored) {
                }
                Db db = new Db();
                AppFrame frame = new AppFrame(db);
                frame.setVisible(true);
            }
        });
    }
}

