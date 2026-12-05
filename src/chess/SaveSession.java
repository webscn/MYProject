package chess;

import java.util.ArrayList;
import java.util.List;

/** Function: 存档会话状态(第几号档/谁的档) + 快照读写, 不碰任何 UI。
 *  <p>Caller: GameScene 开局/退出/回档时 snapshot; SaveScene 列表与读档 */
public class SaveSession
{
    private int currentSlot = 0;
    private String user = null;

    public String getUser()
    {
        return user;
    }

    public void setUser(String user)
    {
        this.user = user;
    }

    public int getCurrentSlot()
    {
        return currentSlot;
    }

    /** 读档成功后接管号位 */
    public void useSlot(int slot)
    {
        currentSlot = slot;
    }

    /** 当前档被删掉时清空号位 */
    public void clearCurrentSlot()
    {
        currentSlot = 0;
    }

    public List<Integer> usedSlots()
    {
        return SaveSlotStore.usedSlots(user);
    }

    public SaveSlotStore.Snapshot load(int slot)
    {
        return SaveSlotStore.load(slot);
    }

    /** 新局: 占一个空号并立刻存一次 */
    public void startNewRecord(int[][] board, boolean redTurn, List<MoveRecord> history, boolean aiGame)
    {
        currentSlot = SaveSlotStore.nextFreeSlot();
        snapshot(board, redTurn, history, aiGame);
    }

    /** 当前号为 0(还没开局)时静默跳过 */
    public void snapshot(int[][] board, boolean redTurn, List<MoveRecord> history, boolean aiGame)
    {
        if (currentSlot <= 0)
        {
            return;
        }
        SaveSlotStore.save(currentSlot, new SaveSlotStore.Snapshot(copy(board), redTurn, user,
                System.currentTimeMillis(), new ArrayList<>(history), aiGame));
    }

    private static int[][] copy(int[][] source)
    {
        int[][] out = new int[10][9];
        for (int r = 0; r < 10; r++)
        {
            System.arraycopy(source[r], 0, out[r], 0, 9);
        }
        return out;
    }
}
