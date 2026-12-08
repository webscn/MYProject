package framework.fx;

import framework.OverlayAnimation;

/**
 * Function: 换场过渡的共同契约 —— 能在"画面被遮住的那一刻"回调一次换内容。
 *  <p>FadeTransition / CircleReveal / WipeTransition 都实现本接口, 因此 SceneManager
 *     不必认识具体过渡类型, 新增过渡语汇时不需要再改它。
 * Caller: SceneManager.switchTo(name, transition)。
 */
public interface SwapTransition
{
    /** Function: 设置"遮罩盖住屏幕那一刻"要执行的动作; 各实现返回自身类型, 便于链式调用。 */
    OverlayAnimation setSwap(Runnable swap);
}
