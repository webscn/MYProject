import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public final class Animator 
{
    private final Map<Class<?>, List<Animation>> active = new LinkedHashMap<>();
    public void addAnimation(Animation a) 
    {
        active.computeIfAbsent(a.getClass(), k -> new ArrayList<>()).add(a);
    }
    public void updateAnimations() 
    {
        for (List<Animation> bucket : active.values()) 
            for (int i = bucket.size() - 1; i >= 0; i--) 
                if (bucket.get(i).done()) 
                {
                    bucket.get(i).dispose();
                    bucket.remove(i);
                } 
                else 
                    bucket.get(i).tick();
    }
    public void overlayAnimations(Graphics2D g) 
    {
        for (List<Animation> animationsList : active.values())
            for (Animation animation : animationsList) 
                animation.overlay(g);
    }
    public void removeAnimations(Class<?> type)
    {
        List<Animation> bucket = active.remove(type);
        if (bucket != null)
            for (Animation a : bucket) a.dispose();
    }
    public void clearAnimations() 
    {
        for (List<Animation> bucket : active.values())
            for (Animation a : bucket) 
                a.dispose();
        active.clear();
    }
}