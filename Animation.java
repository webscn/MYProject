import java.awt.Graphics2D;

public interface Animation
{
    void tick();
    boolean done();
    void dispose();
    default void overlay(Graphics2D g){}
    
}