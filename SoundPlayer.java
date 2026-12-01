import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.File;

/** Function: 编号素材音效: 工作目录下的 sound_1.wav … sound_16.wav, 缺号静音(不做任何合成)
 *  <p>Caller: GameSystem 的按钮/选子/走子/吃子回调 */
public final class SoundPlayer
{
    // 素材编号: 文件名 sound_<n>.wav; 用的时候从目标号往前找, 找到第一个存在的就播
    public static final int FILE_CAPTURE = 1; // 吃子: sound_1
    public static final int FILE_MOVE = 2;    // 走子: sound_2
    public static final int FILE_SELECT = 3;  // 选子: sound_3
    public static final int FILE_CLICK = 4;   // 界面按钮: sound_4
    public static final int FILE_CHECK = 5;   // 将军: sound_5
    public static final int FILE_WIN = 6;     // 胜负: sound_6
    private static final int MAX_SLOT = 16; // 最多认到 sound_16
    private static final String[] EXTENSIONS = {".wav", ".wave", ".aiff", ".au"}; // JDK 自带解码器只认这些; mp3 必须先转 wav
    private static SoundPlayer instance = null; // 懒创建: 第一次 playSlot/getInstance 才建
    private final Clip[] slotClips = new Clip[MAX_SLOT + 1]; // 下标 = 编号, null = 还没加载
    private final boolean[] slotMissing = new boolean[MAX_SLOT + 1]; // 加载不到过的编号: 别每次播放都去戳磁盘
    private boolean muted = false; // 静音开关: 不释放 Clip, 只是播放时早退
    private boolean disabled = false; // 一次设备失败永久关闭: 无音频设备时不要反复抛异常
    //-----------------------------------单例---------------------------------------
    /** Function: 取单例
     *  <p>Caller: 任意 */
    public static SoundPlayer getInstance()
    {
        if (instance == null)
        {
            instance = new SoundPlayer();
        }
        return instance;
    }
    private SoundPlayer() {} // 单例: 不许 new
    //-----------------------------------播放---------------------------------------
    /** Function: 播放编号素材: 只认自己的编号, 没有对应文件就静音(不回退到别的编号)
     *  <p>Caller: GameSystem 的按钮/选子/走子/吃子回调
     *  @param index 素材编号(FILE_XXX) */
    public void playSlot(int index)
    {
        if (muted || disabled)
        {
            return;
        }
        Clip clip = slot(Math.min(Math.max(index, 1), MAX_SLOT));
        if (clip != null)
        {
            playClip(clip);
        }
        // 没有这个编号的素材: 什么都不做, 静音
    }
    /** Function: 播一个 Clip: 连点从头发声, 不叠加成噪声
     *  <p>Caller: playSlot */
    private void playClip(Clip clip)
    {
        if (clip.isRunning())
        {
            clip.stop(); // 上一次还没放完: 掐掉重头, 听感是"点一下响一下"
        }
        clip.setFramePosition(0);
        clip.start();
    }
    public void setMuted(boolean muted) { this.muted = muted; }
    public boolean isMuted() { return muted; }
    /** Function: 释放全部 Clip 与设备线路; 之后播放全部早退
     *  <p>Caller: 关闭游戏时(可选, JVM 退出也会回收) */
    public void close()
    {
        for (Clip clip : slotClips)
        {
            if (clip != null)
            {
                clip.close();
            }
        }
        disabled = true; // 关过就不再播: 复用关闭过的 Clip 会抛异常
    }
    //-----------------------------------加载---------------------------------------
    /** Function: 取编号素材的 Clip: 第一次用到才去读磁盘, 读不到记进 slotMissing 免得反复戳
     *  <p>Caller: playSlot */
    private synchronized Clip slot(int index)
    {
        if (slotClips[index] != null || slotMissing[index] || disabled)
        {
            return slotClips[index];
        }
        for (String extension : EXTENSIONS)
        {
            File file = new File("sound_" + index + extension); // 相对工作目录: 直接放项目根(与 out 同级)
            if (!file.isFile())
            {
                continue;
            }
            try
            {
                Clip clip = AudioSystem.getClip();
                clip.open(AudioSystem.getAudioInputStream(file));
                slotClips[index] = clip;
                return clip;
            }
            catch (UnsupportedAudioFileException e)
            {
                continue; // 常见于把 mp3 改名成 .wav: 换后缀继续找, 全都不行就记缺失
            }
            catch (Exception e) // 设备被占/线路不可用: 整体静音, 别刷异常
            {
                disabled = true;
                return null;
            }
        }
        slotMissing[index] = true; // 这个编号没有可用文件
        return null;
    }
}
