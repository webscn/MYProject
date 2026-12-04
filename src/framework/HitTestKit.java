package framework;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Function: 命中遍历 —— 从根节点出发, 找出「世界坐标点落在哪些节点内」的整条链(由外到内)。
 * <p>坐标约定: {@code worldX} / {@code worldY} 从入口到出口**始终是同一个世界坐标**;
 * 逐层下传的是「父节点局部坐标」, 到了子节点再用它的 {@link Transform} 换算成本地坐标。
 * 根节点的父空间就是世界空间, 所以第一次下传时两者相等。
 * <p>链序是前序(根在前、越深层越靠后), 链尾(最后加入的)是最内层命中的节点,
 * 也就是鼠标真正指向的那一个。{@link InputRouter} 依赖这个方向: 它从链尾往前找最内层
 * 可点击节点, 从链头往后给外层节点补发 NONE。
 */
public final class HitTestKit
{
    private HitTestKit() { }

    /**
     * Function: 收集世界坐标点命中的节点链, 由外到内排列。
     *
     * @param root   遍历起点, 通常是一棵场景树的根
     * @param worldX 世界坐标 X
     * @param worldY 世界坐标 Y
     * @return 命中链; 没有任何节点命中时返回空列表, 不会返回 null
     */
    public static List<Node.HitInfo> collectHitChainForWorldPoint(Node root, double worldX, double worldY)
    {
        Objects.requireNonNull(root, "root");
        List<Node.HitInfo> chain = new ArrayList<>();
        collect(root, worldX, worldY, worldX, worldY, chain);
        return chain;
    }
    private static void collect(Node node, double worldX, double worldY,
                                double parentLocalX, double parentLocalY,
                                List<Node.HitInfo> chain)
    {
        if (!node.isVisible() || !node.isHitTestEnabled()) return;

        Transform transform = node.rawTransform();
        double nodeLocalX = transform.nodeLocalXFromParentLocalX(parentLocalX);
        double nodeLocalY = transform.nodeLocalYFromParentLocalY(parentLocalY);

        // 包围盒在本节点自己的局部空间里, 所以必须用 nodeLocal 比, 用 parentLocal 比会
        // 把「位置不为 (0,0)」的节点全部判成界外 —— 棋子因此永远点不中。
        Node.Bounds bounds = node.rawBounds();
        if (nodeLocalX < bounds.min().x() || nodeLocalX > bounds.max().x()
                || nodeLocalY < bounds.min().y() || nodeLocalY > bounds.max().y())
            return;

        // 先登记自身再递归: 链序必须是「根 -> ... -> 最内层」, 与 InputRouter 的扫描方向一致。
        // 反过来的话 topInfo 从链尾扫到的是最外层, 点到棋子会命中棋盘。
        // 自身没命中时仍然要下探子节点: 根节点与若干纯容器尺寸是 (0,0)。
        if (node.containsLocalPoint(nodeLocalX, nodeLocalY))
            chain.add(new Node.HitInfo(node, new Vec2(worldX, worldY), new Vec2(nodeLocalX, nodeLocalY)));

        List<Node> children = node.rawChildren();
        for (int i = 0; i < children.size(); i++)
            collect(children.get(i), worldX, worldY, nodeLocalX, nodeLocalY, chain);
    }
}
