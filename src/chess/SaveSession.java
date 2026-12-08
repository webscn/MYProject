package chess;
import java.util.ArrayList;
import java.util.List;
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
    public void useSlot(int slot)
    {
        currentSlot = slot;
    }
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
        return SaveSlotStore.load(slot, user);
    }
    public void startNewRecord(int[][] board, boolean redTurn, List<MoveRecord> history, boolean aiGame)
    {
        currentSlot = SaveSlotStore.nextFreeSlot(user);
        snapshot(board, redTurn, history, aiGame);
    }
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
