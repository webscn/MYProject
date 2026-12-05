"""象棋规则引擎（Python 版）。

与 Java 侧 Rules 的语义对齐：棋子编号 1-16 为红、17-32 为黑，棋盘 10 行 9 列，
第 0 行黑方底线、第 9 行红方底线；类型归一化沿用 Java 的 (id-1)%16 规则，
方便后续做两边的合法走法差分测试。

Function: 走法生成、将军/将死/困毙判定、对局状态与重复局面判和。
Caller: encoding / mcts / 训练管线；不依赖任何第三方库。
"""

RED, BLACK = True, False

ROOK, HORSE, ELEPHANT, ADVISOR, GENERAL, CANNON, PAWN = 0, 1, 2, 3, 4, 9, 11

MAX_PLY = 200

OPENING = [
    [17, 18, 19, 20, 21, 22, 23, 24, 25],
    [0, 0, 0, 0, 0, 0, 0, 0, 0],
    [0, 26, 0, 0, 0, 0, 0, 27, 0],
    [28, 0, 29, 0, 30, 0, 31, 0, 32],
    [0, 0, 0, 0, 0, 0, 0, 0, 0],
    [0, 0, 0, 0, 0, 0, 0, 0, 0],
    [12, 0, 13, 0, 14, 0, 15, 0, 16],
    [0, 10, 0, 0, 0, 0, 0, 11, 0],
    [0, 0, 0, 0, 0, 0, 0, 0, 0],
    [1, 2, 3, 4, 5, 6, 7, 8, 9],
]


def color_of(pid):
    return pid < 17


def type_of(pid):
    t = (pid - 1) % 16
    if 5 <= t <= 8:
        return 8 - t
    if t == 10:
        return 9
    if t >= 12:
        return 11
    return t


def in_board(r, c):
    return 0 <= r < 10 and 0 <= c < 9


def in_palace(r, c, red):
    if not 3 <= c <= 5:
        return False
    return 7 <= r <= 9 if red else 0 <= r <= 2


def on_own_side(r, red):
    return r >= 5 if red else r <= 4


def _count_between(board, fr, fc, tr, tc):
    n = 0
    if fr == tr:
        lo, hi = min(fc, tc), max(fc, tc)
        for c in range(lo + 1, hi):
            if board[fr][c]:
                n += 1
    else:
        lo, hi = min(fr, tr), max(fr, tr)
        for r in range(lo + 1, hi):
            if board[r][fc]:
                n += 1
    return n


def can_reach(board, fr, fc, tr, tc):
    """几何可达性：只看走法与路径，不管走后是否自将。"""
    if not in_board(fr, fc) or not in_board(tr, tc):
        return False
    pid = board[fr][fc]
    if pid == 0 or (fr == tr and fc == tc):
        return False
    dst = board[tr][tc]
    if dst and color_of(dst) == color_of(pid):
        return False

    red = color_of(pid)
    t = type_of(pid)
    dr, dc = tr - fr, tc - fc

    if t == ROOK:
        if dr and dc:
            return False
        return _count_between(board, fr, fc, tr, tc) == 0

    if t == CANNON:
        if dr and dc:
            return False
        n = _count_between(board, fr, fc, tr, tc)
        return n == 0 if dst == 0 else n == 1

    if t == HORSE:
        if (abs(dr), abs(dc)) not in ((2, 1), (1, 2)):
            return False
        if abs(dr) == 2:
            return board[fr + (1 if dr > 0 else -1)][fc] == 0
        return board[fr][fc + (1 if dc > 0 else -1)] == 0

    if t == ELEPHANT:
        if abs(dr) != 2 or abs(dc) != 2:
            return False
        if not on_own_side(tr, red):
            return False
        return board[(fr + tr) // 2][(fc + tc) // 2] == 0

    if t == ADVISOR:
        if abs(dr) != 1 or abs(dc) != 1:
            return False
        return in_palace(tr, tc, red)

    if t == GENERAL:
        if abs(dr) + abs(dc) != 1:
            return False
        return in_palace(tr, tc, red)

    if t == PAWN:
        fwd = -1 if red else 1
        if dr == fwd and dc == 0:
            return True
        crossed = tr <= 4 if red else tr >= 5
        return crossed and dr == 0 and abs(dc) == 1

    return False


def find_general(board, red):
    for r in range(10):
        for c in range(9):
            pid = board[r][c]
            if pid and color_of(pid) == red and type_of(pid) == GENERAL:
                return r, c
    return None


def is_checked(board, red):
    g = find_general(board, red)
    if g is None:
        return True
    gr, gc = g

    other = find_general(board, not red)
    if other is not None:
        orow, ocol = other
        if ocol == gc and _count_between(board, gr, gc, orow, ocol) == 0:
            return True

    for r in range(10):
        for c in range(9):
            pid = board[r][c]
            if pid == 0 or color_of(pid) == red:
                continue
            if can_reach(board, r, c, gr, gc):
                return True
    return False


def is_legal(board, fr, fc, tr, tc):
    if not can_reach(board, fr, fc, tr, tc):
        return False
    mover = board[fr][fc]
    red = color_of(mover)
    captured = board[tr][tc]
    board[tr][tc] = mover
    board[fr][fc] = 0
    bad = is_checked(board, red)
    board[fr][fc] = mover
    board[tr][tc] = captured
    return not bad


def legal_moves(board, red):
    out = []
    for r in range(10):
        for c in range(9):
            pid = board[r][c]
            if pid == 0 or color_of(pid) != red:
                continue
            for tr in range(10):
                for tc in range(9):
                    if is_legal(board, r, c, tr, tc):
                        out.append((r, c, tr, tc))
    return out


# 训练期判和用的子力价值，下标是“槽位”(pid-1)%16，顺序与开局摆法一致:
# 車馬象士將士象馬車 炮炮兵兵兵兵兵
PIECE_VALUE = (9.0, 4.0, 2.0, 2.0, 0.0, 2.0, 2.0, 4.0,
               9.0, 4.5, 4.5, 1.0, 1.0, 1.0, 1.0, 1.0)


def material(board):
    """Function: 红方子力总值减黑方子力总值。
    Caller: selfplay 在“重复/超手判和”时做训练期裁决（bootstrap 用）。
    """
    diff = 0.0
    for row in board:
        for pid in row:
            if pid == 0:
                continue
            value = PIECE_VALUE[(pid - 1) % 16]
            diff += value if pid <= 16 else -value
    return diff

def has_any_legal_move(board, red):
    for r in range(10):
        for c in range(9):
            pid = board[r][c]
            if pid == 0 or color_of(pid) != red:
                continue
            for tr in range(10):
                for tc in range(9):
                    dst = board[tr][tc]
                    if dst and color_of(dst) == red:
                        continue
                    if is_legal(board, r, c, tr, tc):
                        return True
    return False


def is_checkmate(board, red):
    return is_checked(board, red) and not has_any_legal_move(board, red)


def is_stalemate(board, red):
    return not is_checked(board, red) and not has_any_legal_move(board, red)


class GameState:
    """可撤销的对局状态；重复局面第三次出现判和，超 MAX_PLY 手判和。"""

    def __init__(self, board=None, red_to_move=True, max_ply=MAX_PLY):
        self.board = [row[:] for row in (OPENING if board is None else board)]
        self.red_to_move = red_to_move
        self.max_ply = max_ply
        self.ply = 0
        self._stack = []
        self._rep = {self.key(): 1}

    def key(self):
        return (tuple(tuple(row) for row in self.board), self.red_to_move)

    def copy(self):
        other = GameState(self.board, self.red_to_move, self.max_ply)
        other.ply = self.ply
        other._rep = dict(self._rep)
        return other

    def legal_moves(self):
        return legal_moves(self.board, self.red_to_move)

    def rep_count(self):
        return self._rep.get(self.key(), 1)

    def make_move(self, move):
        fr, fc, tr, tc = move
        pid = self.board[fr][fc]
        if pid == 0:
            raise ValueError("no piece on %r" % (move,))
        captured = self.board[tr][tc]
        self.board[tr][tc] = pid
        self.board[fr][fc] = 0
        self._stack.append((move, captured))
        self.ply += 1
        self.red_to_move = not self.red_to_move
        k = self.key()
        self._rep[k] = self._rep.get(k, 0) + 1
        return captured

    def undo_move(self):
        move, captured = self._stack.pop()
        k = self.key()
        n = self._rep[k] - 1
        if n <= 0:
            del self._rep[k]
        else:
            self._rep[k] = n
        fr, fc, tr, tc = move
        self.board[fr][fc] = self.board[tr][tc]
        self.board[tr][tc] = captured
        self.ply -= 1
        self.red_to_move = not self.red_to_move

    def is_draw(self):
        """重复局面第三次出现、或超过 MAX_PLY 手 → 和棋。"""
        if self._rep.get(self.key(), 0) >= 3:
            return True
        return self.ply >= self.max_ply

    def winner_red(self):
        """None=未结束；1.0 红胜；-1.0 黑胜；0.0 和棋。无着可走的一方判负（含困毙）。"""
        if not has_any_legal_move(self.board, self.red_to_move):
            return -1.0 if self.red_to_move else 1.0
        if self.is_draw():
            return 0.0
        return None

    def side_value(self, winner_red):
        """把红方视角的胜负换算成“当前行动方视角”。"""
        return winner_red if self.red_to_move else -winner_red

    def is_terminal(self):
        return self.winner_red() is not None
