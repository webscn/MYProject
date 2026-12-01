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
                frame.setSize(830, 700); // 棋盘 620×682 + 右侧栏 200 (md 788×682 是纯棋盘, 不含右栏)
                GameSystem.initial(); // 唯一创建入口, 幂等; 不许在构造期外用 getInstance() 造人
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
                canvas.setFocusable(true); //让canvas获得焦点，否则无法响应鼠标事件
                canvas.setBackground(Color.BLACK); // 深底: 泛光/提示点在黑底上更亮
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