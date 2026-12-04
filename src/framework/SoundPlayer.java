package framework;

import java.io.File;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Function: 编号素材音效: 工作目录下的 sound_1.wav … sound_16.wav, 缺号静音(不做任何合成)
 *  <p>Caller: 内容层的按钮/选子/走子/吃子回调 */
public final class SoundPlayer
{

    public static final int FILE_CAPTURE = 1;
    public static final int FILE_MOVE = 2;
    public static final int FILE_SELECT = 3;
    public static final int FILE_CLICK = 4;
    private static final int MAX_SLOT = 16;
    private static final String[] EXTENSIONS = {".wav", ".wave", ".aiff", ".au"};
    private static SoundPlayer instance = null;
    private final Clip[] slotClips = new Clip[MAX_SLOT + 1];
    private final boolean[] slotMissing = new boolean[MAX_SLOT + 1];
    private boolean disabled = false;
    private boolean warmedUp = false;

    public static SoundPlayer getInstance()
    {
        if (instance == null)
        {
            instance = new SoundPlayer();
        }
        return instance;
    }
    private SoundPlayer() {}

    public void warmUp()
    {
        if (warmedUp)
        {
            return;
        }
        warmedUp = true;
        Thread thread = new Thread(() ->
        {
            for (int i = 1; i <= MAX_SLOT; i++)
            {
                if (disabled)
                {
                    return;
                }
                slot(i);
            }
        }, "sound-warmup");
        thread.setDaemon(true);
        thread.start();
    }

    public void playSlot(int index)
    {
        if (disabled)
        {
            return;
        }
        Clip clip = slot(Math.min(Math.max(index, 1), MAX_SLOT));
        if (clip != null)
        {
            playClip(clip);
        }

    }

    private void playClip(Clip clip)
    {
        if (clip.isRunning())
        {
            clip.stop();
        }
        clip.setFramePosition(0);
        clip.start();
    }

    private synchronized Clip slot(int index)
    {
        if (slotClips[index] != null || slotMissing[index] || disabled)
        {
            return slotClips[index];
        }
        for (String extension : EXTENSIONS)
        {
            File file = new File("sound_" + index + extension);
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
                continue;
            }
            catch (Exception e)
            {
                disabled = true;
                return null;
            }
        }
        slotMissing[index] = true;
        return null;
    }
}
