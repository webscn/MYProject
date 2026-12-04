package chess;

import framework.KeyTracker;
import framework.MouseTracker;

import java.awt.*;
import javax.swing.*;

public class ChessApp
{
    public static void main(String[] args)
    {
        SwingUtilities.invokeLater
        (
            () ->
            {
                JFrame frame = new JFrame("Node Scale+Move Test");
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                frame.setSize(830, 700);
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
