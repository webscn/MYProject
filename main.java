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
                frame.setSize(500, 400);
                GameSystem gameSystem = GameSystem.getInstance();
                JPanel canvas = new JPanel() 
                {
                    @Override
                    protected void paintComponent(Graphics g) 
                    {
                        super.paintComponent(g);
                        gameSystem.paint((Graphics2D) g);
                    }
                };
                MouseTracker.initialMouseTracker(canvas);
                KeyTracker.initialKeyTracker(canvas);
                canvas.setFocusable(true); //让canvas获得焦点，否则无法响应鼠标事件
                canvas.setBackground(Color.WHITE);
                frame.add(canvas);
                frame.setVisible(true);
                new javax.swing.Timer(30, e -> 
                {
                    
                    gameSystem.update();
                    canvas.repaint();
                }).start();
            }
        );
    }
}