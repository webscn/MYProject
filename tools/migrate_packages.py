"""一次性迁移：把 src 下的类重排成"框架 / 内容"两分的 4 包结构。

Function: 重写每个类的 package 声明、按新包重新生成跨包 import、移动到 src/<pkg>/<Class>.java。
          类内部逻辑零改动；只动 package 行、import 行与文件位置。
Note:      源可以是任意既有包结构（本脚本会先剥掉旧的 package 行与项目内 import）。
           包级可见性（无修饰符成员）跨包失效的问题由随后的编译修错阶段处理。
"""

import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src")

GROUPS = {
    # 框架内核：树 / 事件 / 帧循环 / 动画 / 音频
    "framework": [
        "Node", "Scene", "Router", "Element", "Ui", "Theme",
        "Animation", "OverLayAnimation", "Animator", "Countdown",
        "Easing", "Tween", "PairTween", "Pair",
        "MouseAction", "MouseActionType", "MouseTracker", "KeyTracker",
        "Clickable", "Focusable", "Inputable", "Rollable",
        "SoundPlayer",
    ],
    # 框架内置控件
    "framework.widget": [
        "Button", "ButtonState", "TextElement", "TextShape", "TextBoxNode",
        "ShapeElement", "LineElement", "ListNode", "ListRowNode",
    ],
    # 框架内置特效
    "framework.fx": [
        "FadeTransition", "RippleOverlay", "GridRevealOverlay",
        "GlowShapeElement", "GlowTextElement", "BreathAnimation",
    ],
    # 象棋内容：逻辑 + 视图元素 + 入口
    "chess": [
        "GameSystem", "BoardState", "Rules", "MoveRecord", "SaveManager",
        "BoardNode", "PieceNode", "DeskNode", "HintNode",
        "main",
    ],
}

PKG_OF = {}
for pkg, names in GROUPS.items():
    for n in names:
        PKG_OF[n] = pkg

IMPORT_RE = re.compile(r"^\s*import\s+[\w.*]+\s*;\s*$")
PACKAGE_RE = re.compile(r"^\s*package\s+[\w.]+\s*;\s*$")


def split_imports(text):
    """返回 (import 行列表, 去掉 package/import 行后的正文)。"""
    imports, body = [], []
    for line in text.splitlines(True):
        if IMPORT_RE.match(line):
            imports.append(line.strip())
        elif PACKAGE_RE.match(line):
            continue
        else:
            body.append(line)
    return imports, "".join(body)


def referenced_classes(body, self_name, self_pkg):
    """扫描正文，返回需要 import 的外部类（去重、排除自身与同包）。"""
    found = set()
    for name, pkg in PKG_OF.items():
        if name == self_name or pkg == self_pkg:
            continue
        if re.search(r"\b" + re.escape(name) + r"\b", body):
            found.add(name)
    return sorted(found, key=lambda n: (PKG_OF[n], n))


def discover():
    """递归找出 src 下所有 java 文件，返回 [(class, path)]。"""
    out = []
    for dirpath, _dirs, files in os.walk(SRC):
        for f in files:
            if f.endswith(".java"):
                out.append((f[:-5], os.path.join(dirpath, f)))
    return sorted(out)


def main():
    found = discover()
    classes = [c for c, _p in found]
    missing = [c for c in classes if c not in PKG_OF]
    stale = [c for c in PKG_OF if c not in classes]
    if missing:
        print("未归类的类（脚本拒绝继续）：", missing)
        return 1
    if stale:
        print("清单里有但磁盘上找不到的类：", stale)
        return 1
    dup = [c for c in classes if classes.count(c) > 1]
    if dup:
        print("同类名出现在多个包（脚本拒绝继续）：", sorted(set(dup)))
        return 1

    old_dirs = sorted({os.path.dirname(p) for _c, p in found}, key=len, reverse=True)

    moved = []
    for cls, path in found:
        pkg = PKG_OF[cls]
        with open(path, "r", encoding="utf-8", newline="") as fh:
            text = fh.read()

        existing_imports, rest = split_imports(text)
        # 只保留 JDK 的 import，项目内 import 全部按新包重新生成
        own = [i for i in existing_imports if "java." in i or "javax." in i]

        needed = referenced_classes(rest, cls, pkg)
        new_imports = ["import %s.%s;" % (PKG_OF[n], n) for n in needed]

        header = ["package %s;" % pkg, ""]
        all_imports = sorted(set(new_imports))
        if all_imports:
            header.append("\n".join(all_imports))
            header.append("")
        if own:
            header.append("\n".join(sorted(own)))
            header.append("")

        out_text = "\n".join(header) + rest.lstrip("\n")

        out_dir = os.path.join(SRC, *pkg.split("."))
        os.makedirs(out_dir, exist_ok=True)
        out_path = os.path.join(out_dir, cls + ".java")
        with open(out_path, "w", encoding="utf-8", newline="") as fh:
            fh.write(out_text)
        if os.path.abspath(out_path) != os.path.abspath(path):
            os.remove(path)
        moved.append((cls, pkg, len(needed)))

    # 清掉迁移后变空的旧目录
    for d in old_dirs:
        try:
            if os.path.isdir(d) and not os.listdir(d):
                os.rmdir(d)
        except OSError:
            pass

    for cls, pkg, n in moved:
        print("%-18s -> %-16s (+%d import)" % (cls, pkg, n))
    print("\n共迁移 %d 个类，落在 %d 个包" % (len(moved), len(GROUPS)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
