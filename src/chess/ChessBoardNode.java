package chess;

import framework.Clickable;
import framework.EasingCurve;
import framework.GameConstants;
import framework.MouseAction;
import framework.MouseActionType;
import framework.Node;
import framework.Vec2;
import framework.fx.GridRevealOverlay;
import framework.UiFactory;
import framework.widget.LineElement;
import framework.widget.ShapeElement;
import framework.widget.TextElement;
import framework.widget.TextLayout;

import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
public class ChessBoardNode extends Node implements Clickable
{
    public static final int CELL = 62;
    public static final int PAD = 26;
    public static final int MARGIN = 36;
    /** Function: 棋盘在场景里的左上角; 棋子、提示这类挂在场景根上的世界坐标从它推出来 */
    public static final int BOARD_X = 148;
    public static final int BOARD_Y = 125;
    private final List<Line2D> gridLines = new ArrayList<>();
    private Vec2 mouseOnBoard = null;
    public ChessBoardNode()
    {
        super();
        int w = MARGIN * 2 + CELL * 8;
        int h = MARGIN * 2 + CELL * 9;
        setSize(new Vec2(w, h));
        setPosition(new Vec2(BOARD_X, BOARD_Y));
        buildElements(w, h);
        addMouseReaction(this::handlePressOnBoard);
        addAnimation(new GridRevealOverlay(this::getMouseOnBoard, gridLines, 20).by(EasingCurve.EASE_OUT_QUAD));
    }
    public Vec2 getMouseOnBoard()
    {
        return mouseOnBoard;
    }

    private void handlePressOnBoard(MouseAction action)
    {
        if (action.action() == MouseActionType.EXIT)
        {
            mouseOnBoard = null;
            return;
        }
        // 直接用命中目标(本节点)的局部坐标: 祖先挂在哪、自身缩放到多少都由框架算好,
        // 业务侧不再做「世界坐标减自身 position」这类只在父节点位于原点时才成立的换算。
        mouseOnBoard = action.localPoint();
    }
    public static double cellCenterX(int col){return MARGIN + col * CELL;}
    public static double cellCenterY(int row){return MARGIN + row * CELL;}

    private void buildElements(int w, int h)
    {
        addElement(new ShapeElement(UiFactory.createRoundedRect(w, h, 16), 58));
        for (int r = 0; r < 10; r++)
        {
            createGridLine(cellCenterX(0), cellCenterY(r) + 0.5, cellCenterX(8), cellCenterY(r) + 0.5);
        }
        for (int c = 0; c < 9; c++)
        {
            double x = cellCenterX(c) + 0.5;
            if (c == 0 || c == 8)
            {
                createGridLine(x, cellCenterY(0), x, cellCenterY(9));
            }
            else
            {
                createGridLine(x, cellCenterY(0), x, cellCenterY(4));
                createGridLine(x, cellCenterY(5), x, cellCenterY(9));
            }
        }
        createGridLine(cellCenterX(3), cellCenterY(0), cellCenterX(5), cellCenterY(2));
        createGridLine(cellCenterX(5), cellCenterY(0), cellCenterX(3), cellCenterY(2));
        createGridLine(cellCenterX(3), cellCenterY(7), cellCenterX(5), cellCenterY(9));
        createGridLine(cellCenterX(5), cellCenterY(7), cellCenterX(3), cellCenterY(9));
        double riverY = (cellCenterY(4) + cellCenterY(5)) / 2.0;
        addElement(new TextElement(new TextLayout("楚 河", new Vec2(cellCenterX(2), riverY)), 69));
        addElement(new TextElement(new TextLayout("漢 界", new Vec2(cellCenterX(6), riverY)), 69));
    }

    private void createGridLine(double x1, double y1, double x2, double y2)
    {
        gridLines.add(new Line2D.Double(x1, y1, x2, y2));
        addElement(new LineElement(x1, y1, x2, y2, 59, GameConstants.BOARD_GRID_LINE_WIDTH));
    }

    private List<Consumer<MouseAction>> reactions = new ArrayList<>();
    public List<Consumer<MouseAction>> getReactions()
    {
        return reactions;
    }
    public Vec2 localPointToCellIndex(Vec2 point)
    {
        int c = (int) Math.round((point.x() - MARGIN) / (double) CELL);
        int r = (int) Math.round((point.y() - MARGIN) / (double) CELL);
        if (c < 0 || c > 8 || r < 0 || r > 9)
        {
            return null;
        }
        double dx = point.x() - cellCenterX(c);
        double dy = point.y() - cellCenterY(r);
        if (Math.sqrt(dx * dx + dy * dy) > GameConstants.BOARD_CELL_HIT_RADIUS)
        {
            return null;
        }
        return new Vec2(c, r);
    }
}
