import javax.swing.*;
import java.awt.*;

public class main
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
                GameSystem.initial();
                JPanel canvas = new JPanel()
                {
                    @Override
                    protected void paintComponent(Graphics g)
                    {
                        super.paintComponent(g);
                        GameSystem.getInstance().paint((Graphics2D) g);
                    }
                };
                MouseTracker.initialMouseTracker(canvas);
                KeyTracker.initialKeyTracker(canvas);
                canvas.setFocusable(true);
                canvas.setBackground(Color.BLACK);
                frame.add(canvas);
                frame.setVisible(true);
                new javax.swing.Timer(10, e ->
                {

                    GameSystem.getInstance().update();
                    canvas.repaint();
                }).start();
            }
        );
    }
}
