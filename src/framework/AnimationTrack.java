package framework;

import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class AnimationTrack
{
    private final Map<Object, List<Animation>> active = new LinkedHashMap<>();
    public void addAnimation(Object key, Animation a)
    {
        // List<Animation> list = active.get(key);
        // if (list == null) 
        // {
        //     list = new ArrayList<>();
        //     active.put(key, list);
        // }
        // list.add(a);
        active.computeIfAbsent(key, (Object k/*就是传入key*/) -> {return new ArrayList<>(); }).add(a);//如果不存在时执行lambda,把返回值加进哈希
    }
        public void addAnimation(Animation a){addAnimation(a.getClass(), a);}
    public void updateAnimations()
    {
        // 快照 key 集合: 结束回调里可能调用 removeAnimations*, 直接在 active 上遍历会 CME
        for (Map.Entry<Object, List<Animation>> entry : new ArrayList<>(active.entrySet()))
        {
            List<Animation> animations = entry.getValue();
            for (int i = animations.size() - 1; i >= 0; i--) // 经典反向更新防止remove后iD偏移
                if (animations.get(i).done())
                {
                    animations.get(i).dispose();
                    animations.remove(i);
                }
                else
                    animations.get(i).advance();
            // 桶已空则摘掉 key, 否则 active 会随历史 key 无限增长
            if (animations.isEmpty() && active.get(entry.getKey()) == animations)
                active.remove(entry.getKey());
        }
    }
    /** Function: 只让 {@link OverlayAnimation} 参与叠加层绘制; 普通动画不会被调用。 */
    public void overlayAnimations(Graphics2D g)
    {
        for (List<Animation> animationsList : active.values())
            for (Animation animation : animationsList)
                if (animation instanceof OverlayAnimation)
                    ((OverlayAnimation) animation).overlay(g);
    }
    /** Function: 移除某个 key 下的全部动画并逐个 dispose; key 不存在时静默返回。 */
    public void removeAnimations(Object key)
    {
        List<Animation> bucket = active.remove(Objects.requireNonNull(key, "key"));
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
