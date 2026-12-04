package framework;

import java.awt.Graphics2D;

/**
 * Function: 需要绘制叠加层的动画基类。
 *
 * 与 {@link Animation} 的区别: {@code overlay} 只存在于本类, 普通动画基类没有这个方法,
 * 因此"覆盖了 overlay 却永远不会被调用"在编译期就不可能发生。
 *
 * {@link AnimationTrack#overlayAnimations(java.awt.Graphics2D)} 只对 {@code OverlayAnimation}
 * 实例调用 {@code overlay}, 普通动画完全跳过该阶段。
 */
public abstract class OverlayAnimation extends Animation
{
    /** Function: 在场景绘制完成后画叠加层; 坐标系为绘制目标的世界坐标。 */
    public abstract void overlay(Graphics2D g);
}
