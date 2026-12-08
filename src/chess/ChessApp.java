package chess;

import framework.KeyTracker;
import framework.MouseTracker;

import java.awt.*;
import javax.swing.*;

public class ChessApp
{
    /** 三套 830x700 的界面统一按这个舞台居中摆放 */
    public static final int STAGE_W = 830;
    public static final int STAGE_H = 700;
    public static final int SCREEN_W = 1080;
    public static final int SCREEN_H = 880;
    public static final int STAGE_X = (SCREEN_W - STAGE_W) / 2;
    public static final int STAGE_Y = (SCREEN_H - STAGE_H) / 2;

    public static void main(String[] args)
    {
        SwingUtilities.invokeLater
        (
            () ->
            {
                JFrame frame = new JFrame("中国象棋");
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                frame.setSize(SCREEN_W, SCREEN_H);
                frame.setResizable(false);
                frame.setLocationRelativeTo(null);
                GameRuntime.initialize();
                JPanel canvas = new JPanel()
                {
                    @Override
                    protected void paintComponent(Graphics g)
                    {
                        super.paintComponent(g);
                        GameRuntime.getInstance().paint((Graphics2D) g);
                    }
                };
                MouseTracker.installOn(canvas);
                KeyTracker.installOn(canvas);
                canvas.setFocusable(true);
                canvas.setBackground(Color.BLACK);
                frame.add(canvas);
                frame.setVisible(true);
                new javax.swing.Timer(10, e ->
                {

                    GameRuntime.getInstance().update();
                    canvas.repaint();
                }).start();
            }
        );
    }
}
