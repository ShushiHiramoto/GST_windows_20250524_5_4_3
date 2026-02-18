package net.wasamon.geister.player;

import java.io.IOException;
import java.util.*;
import net.wasamon.geister.utils.*;

public class NaottiPlayer extends BasePlayer {
    private static double[][] globalRedness = new double[6][6];
    private static int lastFrom = -1, lastTo = -1;
    private static final int MAX_DEPTH = 5;
    
    private static int confirmedTakenBlue = 0;
    private static int confirmedTakenRed = 0;

    private static int turnCount = 0;

    public static void main(String[] args) throws Exception {
        BbUtils.prepare();
        NaottiPlayer p = new NaottiPlayer();
        p.init(args.length > 0 ? args[0] : "127.0.0.1", args.length > 1 ? Integer.parseInt(args[1]) : 10000);
        
        p.setRedItems("BCDE");
        initRednessTable();

        Search searchObj = new Search();
        char[][] prevBoard = null;
        int lastFrom = -1, lastTo = -1;

        GAME_LOOP: while (true) {
            String msg = p.waitBoardInfo();
            if (p.isEnded()) break GAME_LOOP;
            
            String boardData = msg.startsWith("MOV?") ? msg.substring(4) : msg;
            char[][] currentBoard = parseBoardData(boardData);

            

            if (prevBoard != null) {
                int prevE = countEnemyUnits(prevBoard);
                int nowE  = countEnemyUnits(currentBoard);
                int enemyDiff = prevE - nowE;

                System.out.println("[CAPCHK] prevE=" + prevE + " nowE=" + nowE
                        + " enemyDiff=" + enemyDiff
                        + " takenB=" + confirmedTakenBlue + " takenR=" + confirmedTakenRed);
            }

            if (prevBoard != null) {
                updateRedness(prevBoard, currentBoard, p);
            }

            normalizeRedness(currentBoard);
            turnCount++;
            logEnemyRednessList(currentBoard, "after-normalize");

            MoveCommand best = null;
            if (tryImmediateEscape(p)) {
                prevBoard = null; // 
                continue;
            }

            int enemyCount = countEnemyUnits(currentBoard);
            double[][] rednessCopy = deepCopyDouble(globalRedness);

            /* 
            if(best == null){
               best = thinkPerfect(currentBoard, rednessCopy, searchObj, MAX_DEPTH + 2,
                 lastFrom, lastTo, confirmedTakenBlue, confirmedTakenRed, enemyCount);
            }
                 */

            if(best == null){
                best = searchObj.think(currentBoard, rednessCopy, MAX_DEPTH,
                     lastFrom, lastTo, confirmedTakenBlue, confirmedTakenRed, enemyCount).first;
            }

            boolean moved = false;
            if (best != null && best.isValid()) {
                Direction d = mapToDirection(best.dir);
                for (Item item : p.getOwnItems()) {
                    if (!item.isTaken() && item.getX() == best.x && item.getY() == best.y && item.isMovable(d)) {
                        
                        prevBoard = deepCopy(currentBoard);
                        applyMyMoveToBoard(prevBoard, best);
                        
                        lastFrom = item.getY() * 6 + item.getX();
                        int[] dy = {-1, 0, 1, 0}, dx = {0, 1, 0, -1};
                        lastTo = (item.getY() + dy[best.dir]) * 6 + (item.getX() + dx[best.dir]);

                        int ny = item.getY() + dy[d.ordinal()];
                        int nx = item.getX() + dx[d.ordinal()];

                        boolean isCapture = (0 <= ny && ny < 6 && 0 <= nx && nx < 6) && (currentBoard[ny][nx] == 'u');
                                                
                        p.move(item.getName(), d);

                        if (isCapture) {
                            String tookColor = p.getLastTookColor();
                            if ("B".equals(tookColor)) confirmedTakenBlue++;
                            else if ("R".equals(tookColor)) confirmedTakenRed++;

                            System.out.println("[CAPTURE] tookColor=[" + tookColor + "] takenB="
                                + confirmedTakenBlue + " takenR=" + confirmedTakenRed);
                        }

                        moved = true;
                        break;
                    }
                }
            }

            if (!moved) {
                executeSafeFallback(p);
                prevBoard = null;
            }
        }
    }

    private static void applyMyMoveToBoard(char[][] board, MoveCommand move) {
        int[] dy = {-1, 0, 1, 0}, dx = {0, 1, 0, -1};
        int nx = move.x + dx[move.dir], ny = move.y + dy[move.dir];
        char myPiece = board[move.y][move.x];
        board[move.y][move.x] = '.';
        board[ny][nx] = myPiece;
    }


    private static void normalizeRedness(char[][] board) {
        int remainingBlueSlots = 4 - confirmedTakenBlue;
        List<int[]> enemyList = new ArrayList<>();
        for(int y=0; y<6; y++) for(int x=0; x<6; x++) if(board[y][x] == 'u') enemyList.add(new int[]{x, y});

        Collections.sort(enemyList, (a, b) -> Double.compare(globalRedness[a[1]][a[0]], globalRedness[b[1]][b[0]]));


        for (int i = 0; i < enemyList.size(); i++) {
            int[] pos = enemyList.get(i);
            if (i >= remainingBlueSlots && globalRedness[pos[1]][pos[0]] < 0) {
                globalRedness[pos[1]][pos[0]] = 0;
            }
        }
    }

    private static int countEnemyUnits(char[][] board) {
        int count = 0;
        for(int y=0;y<6;y++) for(int x=0;x<6;x++) {
            char c = board[y][x];

            if(c == 'u' || c == 'r' || c == 'b') count++;
        }
        return count;
    }

    private static void initRednessTable() {
        for (int y = 0; y < 2; y++) {
            for (int x = 1; x < 5; x++) {
                if (x == 1 || x == 4) globalRedness[y][x] = 400;
                else globalRedness[y][x] = -100;
            }
        }
    }

    private static MoveCommand thinkPerfect(char[][] board, double[][] redness, Search search, int depth, int lF, int lT,int takenB,int takenR,int elementCounts) {
        Pair<MoveCommand, Integer> res = search.think(board, redness, depth, lF, lT, takenB, takenR, elementCounts);
        if (res.second >= 1000000 / 2) {
            /*System.out.println("[Log]  + res.second);
            */
            return res.first;
        }
        return null;
    }

    private static void updateRedness(char[][] prev, char[][] curr, NaottiPlayer p) {
        int enemyRedRemaining = 4 - confirmedTakenRed;
        int fX = -1, fY = -1, tX = -1, tY = -1;
        int prevMyRed = 0;
        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                if (prev[y][x] == 'R') prevMyRed++;
            }
        }


        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                if (curr[y][x] == 'u') globalRedness[y][x] *= 0.92;
                else globalRedness[y][x] = 0;
            }
        }

        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                if (prev[y][x] == 'u' && curr[y][x] != 'u') {
                    fX = x;
                    fY = y;
                } else if (prev[y][x] != 'u' && curr[y][x] == 'u') {
                    tX = x;
                    tY = y;
                }
                if (curr[y][x] == 'u' && enemyRedRemaining >= 2 && isNearEscape(x, y)) {
                    globalRedness[y][x] = clampRedness(globalRedness[y][x] - 80);
                }
                if (curr[y][x] == 'u' && isInOwnCamp(y)) {
                    globalRedness[y][x] = clampRedness(globalRedness[y][x] - 100);
                    if (isNearEscape(x, y)) {
                        globalRedness[y][x] = clampRedness(globalRedness[y][x] - 180);
                    }
                }
            }
        }

        if (fX != -1 && tX != -1) {
            double r = globalRedness[fY][fX];
            globalRedness[fY][fX] = 0;

            int moveDy = tY - fY;
            if (moveDy < 0) r -= 120;
            else if (moveDy > 0) r += 80;

            if (isNearEscape(tX, tY) && enemyRedRemaining >= 2) r -= 180;
            if (isInOwnCamp(tY)) r -= 140;
            if (isNearEscape(tX, tY)) r -= 220;

            int distBefore = minDistanceToOwn(prev, fX, fY);
            int distAfter = minDistanceToOwn(curr, tX, tY);
            if (distBefore >= 0 && distAfter >= 0) {
                if (distAfter < distBefore) r += 90;
                else if (distAfter > distBefore) r -= 50;
            }

            if (isOikakeLike(prev, fY, fX, tY, tX)) {
                r += (prevMyRed == 1) ? 1 : 5;
            }

            // AI.cpp準拠: 脱出口にいたのに脱出せず動いた駒は赤寄り
            if (isEnemyEscapeCell(fX, fY)) r += 1000;

            if (isOwnPieceChar(prev[tY][tX])) r += 260;

            globalRedness[tY][tX] = clampRedness(r);

            // AI.cpp準拠: 脱出口に居座る駒(今動いた駒ではない)は赤寄り
            if (curr[5][0] == 'u' && !(tY == 5 && tX == 0)) {
                globalRedness[5][0] = clampRedness(globalRedness[5][0] + 1000);
            }
            if (curr[5][5] == 'u' && !(tY == 5 && tX == 5)) {
                globalRedness[5][5] = clampRedness(globalRedness[5][5] + 1000);
            }
        }
    }

    private static int minDistanceToOwn(char[][] board, int x, int y) {
        int best = Integer.MAX_VALUE;
        for (int yy = 0; yy < 6; yy++) {
            for (int xx = 0; xx < 6; xx++) {
                if (isOwnPieceChar(board[yy][xx])) {
                    int d = Math.abs(x - xx) + Math.abs(y - yy);
                    if (d < best) best = d;
                }
            }
        }
        return best == Integer.MAX_VALUE ? -1 : best;
    }

    private static boolean isOwnPieceChar(char c) {
        return "ABCDEFGH".indexOf(c) != -1;
    }

    private static double clampRedness(double v) {
        return Math.max(-1000.0, Math.min(1000.0, v));
    }
    private static boolean isNearEscape(int x, int y) {
        if (Math.abs(x - 0) <= 1 && Math.abs(y - 5) <= 1) return true;
        if (Math.abs(x - 5) <= 1 && Math.abs(y - 5) <= 1) return true;
        return false;
    }

    private static boolean isInOwnCamp(int y) {
        return y >= 3;
    }

    private static boolean isEnemyEscapeCell(int x, int y) {
        return (y == 5 && x == 0) || (y == 5 && x == 5);
    }

    private static boolean isOikakeLike(char[][] board, int fromY, int fromX, int toY, int toX) {
        if (isOwnPieceChar(board[toY][toX])) return false;
        int before = adjacentOwnCount(board, fromY, fromX);
        int after = adjacentOwnCount(board, toY, toX);
        return before == 0 && after > 0;
    }

    private static int adjacentOwnCount(char[][] board, int y, int x) {
        int c = 0;
        int[] dy = {-1, 0, 1, 0};
        int[] dx = {0, 1, 0, -1};
        for (int i = 0; i < 4; i++) {
            int ny = y + dy[i], nx = x + dx[i];
            if (0 <= ny && ny < 6 && 0 <= nx && nx < 6 && isOwnPieceChar(board[ny][nx])) c++;
        }
        return c;
    }

    private static boolean tryImmediateEscape(NaottiPlayer p) throws IOException {
        for (Item item : p.getOwnItems()) {
            if (item.isTaken() || item.getColor() != ItemColor.BLUE) continue;
            if ((item.getX() == 0 || item.getX() == 5) && item.getY() == 0) {
                if (item.isMovable(Direction.NORTH)) {
                    p.move(item.getName(), Direction.NORTH);
                    return true;
                }
            }
        }
        return false;
    }

    private static char[][] parseBoardData(String data) {
        char[][] m = new char[6][6];
        for (int i = 0; i < 6; i++) Arrays.fill(m[i], '.');
        for (int i = 0; i < data.length(); i += 3) {
            int x = data.charAt(i)-'0', y = data.charAt(i+1)-'0';
            if (x>=0 && x<6 && y>=0 && y<6) m[y][x] = data.charAt(i+2);
        }
        return m;
    }

    private static char[][] deepCopy(char[][] s) {
        char[][] d = new char[6][6];
        for (int i=0; i<6; i++) d[i] = s[i].clone();
        return d;
    }

    private static double[][] deepCopyDouble(double[][] s) {
        double[][] d = new double[6][6];
        for (int i=0; i<6; i++) d[i] = s[i].clone();
        return d;
    }

    private static Direction mapToDirection(int d) {
        return d==0?Direction.NORTH:d==1?Direction.EAST:d==2?Direction.SOUTH:Direction.WEST;
    }

    private static void executeSafeFallback(BasePlayer p) throws IOException {
        for (Item item : p.getOwnItems()) {
            if (item.isTaken()) continue;
            for (Direction d : Direction.values()) {
                if (item.isMovable(d)) { p.move(item.getName(), d); return; }
            }
        }
    }

    private static void logEnemyRednessList(char[][] board, String phase) {
        System.out.println("\n==== Enemy Redness " + phase
                + " | turn=" + turnCount
                + " | takenB=" + confirmedTakenBlue
                + " | takenR=" + confirmedTakenRed + " ====");

        int enemyCells = 0;
        java.util.HashSet<Character> symbols = new java.util.HashSet<>();
        for (int y = 0; y < 6; y++) for (int x = 0; x < 6; x++) symbols.add(board[y][x]);

        for (int y = 0; y < 6; y++) {
            for (int x = 0; x < 6; x++) {
                if (board[y][x] == 'u') {
                    enemyCells++;
                    double r = globalRedness[y][x];
                    System.out.printf("Enemy at (%d,%d) : redness=%8.1f%n", x, y, r);
                }
            }
        }

        System.out.println("DEBUG: enemyCells(u)=" + enemyCells + " symbols=" + symbols);
    }

}


class Search {
    private static final int INF = 1000000;
    private int[] kiki = new int[36 * 5];
    private List<MoveCommand> choices = new ArrayList<>();

    public Search() {
        int[] dy={-1,0,1,0}, dx={0,1,0,-1};
        Arrays.fill(kiki, -1);
        for(int y=0; y<6; y++) for(int x=0; x<6; x++) {
            int idx = y*6+x, c=0;
            for(int d=0; d<4; d++){
                int ny=y+dy[d], nx=x+dx[d];
                if(ny>=0 && ny<6 && nx>=0 && nx<6) kiki[idx*5+(c++)]=ny*6+nx;
            }
        }
    }

    public Pair<MoveCommand, Integer> think(char[][] matrix, double[][] reds, int depth, int lF, int lT, int takenB, int takenR, int enemyCount) {
        BitBoard bb = new BitBoard();
        bb.fromMatrix(matrix, reds);
        choices.clear();
        int val = negamax(bb, 0, -INF, INF, depth, lF, lT, takenB, takenR, enemyCount);
        if (choices.size() > 1) System.out.println("[Log] Loop prevention: random choice from " + choices.size());
        MoveCommand sel = choices.isEmpty() ? new MoveCommand() : choices.get(new Random().nextInt(choices.size()));
        return new Pair<>(sel, val);
    }

    private int negamax(BitBoard bb, int d, int alpha, int beta, int max, int lF, int lT, int takenB, int takenR, int enemyCount) {
        int win = bb.getWinPlayer(d % 2, 4 - takenB, 4 - takenR);
        if (win <= 1) return (win == d % 2) ? (INF - d) : (-INF + d);
        if (d >= max) return bb.evaluate(d % 2, takenR, enemyCount);

        int[] f=new int[40], t=new int[40];
        int n = bb.makeMoves(d%2, kiki, f, t);
        if (n == 0) return -INF;

        int score = -INF;
        for (int i=0; i<n; i++) {
            BitBoard next = bb.copy();
            next.move(f[i], t[i]);
            int res = -negamax(next, d+1, -beta, -alpha, max, lF, lT, takenB, takenR, enemyCount);
            if (res > score) {
                score = res;
                if (d == 0) { choices.clear(); choices.add(new MoveCommand(f[i]/6, f[i]%6, getDir(f[i], t[i]))); }
            } else if (res == score && d == 0) {
                choices.add(new MoveCommand(f[i]/6, f[i]%6, getDir(f[i], t[i])));
            }
            alpha = Math.max(alpha, score);
            if (alpha >= beta) break;
        }
        return score;
    }
    private int getDir(int f, int t) {
        int dy=t/6-f/6, dx=t%6-f%6;
        return dy==-1?0:dx==1?1:dy==1?2:3;
    }
}

class BitBoard {
    long r, b, p;
    double[] redness = new double[36];

    
    public void fromMatrix(char[][] m, double[][] reds) {
        r = b = p = 0;
        Arrays.fill(redness, 0);
        for (int y=0; y<6; y++) for (int x=0; x<6; x++) {
            int i = y*6+x;
            if (m[y][x] == 'R') r |= (1L << i);
            else if (m[y][x] == 'B') b |= (1L << i);
            else if (m[y][x] == 'u') {
                p |= (1L << i);
                redness[i] = reds[y][x];
            }
        }
    }


    public BitBoard copy() {
        BitBoard n = new BitBoard();
        n.r = r; n.b = b; n.p = p;
        n.redness = redness.clone();
        return n;
    }


    public void move(int f, int t) {
        long mF = (1L << f), mT = (1L << t);
        if ((r & mF) != 0) { r &= ~mF; r |= mT; p &= ~mT; }
        else if ((b & mF) != 0) { b &= ~mF; b |= mT; p &= ~mT; }
        else if ((p & mF) != 0) {
            p &= ~mF; p |= mT;
            redness[t] = redness[f];
            redness[f] = 0;
            r &= ~mT; b &= ~mT;
        }
    }


    public int getWinPlayer(int turn, int remB, int remR) {
        if (r == 0) return 0;
        if (b == 0) return 1;
        if (remB == 0) return 0;
        if (remR == 0) return 1;
        if (turn == 0 && ((b & (1L << 0)) != 0 || (b & (1L << 5)) != 0)) return 0;
        return 2;
    }


    public int evaluate(int turn, int takenR, int enemyCount) {
        int score = 0;
        score += BbUtils.bitCount(b) * 10000;
        int aggressiveBonus = (enemyCount >= 6) ? 7000 : 0;
        long captureRiskWeight = (takenR >= 3) ? 900000L : (long)takenR * takenR * 20000L;

        for (int i=0; i<36; i++) {
            if (((b >> i) & 1) == 1) {
                int y = i/6, x = i%6;
                score += (12 - Math.min(y+x, y+(5-x))) * 25;
                if (y == 0 && (x == 0 || x == 5)) score += 10000;
            }
            if (((p >> i) & 1) == 1) {
                int y = i / 6, x = i % 6;
                if (isInOwnCampRow(y)) {
                    score -= (y - 2) * 3500;
                    if (x == 0 || x == 5) score -= 5000;
                }
                if (isNearOwnEscapeCell(x, y)) {
                    score -= 18000;
                }

                if (redness[i] < -150) {
                    score -= (40000 + aggressiveBonus);
                }
                else {
                    score += (int)captureRiskWeight; 
                }
            }
        }
        return (turn == 0) ? score : -score;
    }

    private boolean isInOwnCampRow(int y) {
        return y >= 3;
    }

    private boolean isNearOwnEscapeCell(int x, int y) {
        if (Math.abs(x - 0) <= 1 && Math.abs(y - 5) <= 1) return true;
        if (Math.abs(x - 5) <= 1 && Math.abs(y - 5) <= 1) return true;
        return false;
    }


    public int makeMoves(int t, int[] k, int[] f, int[] to) {
        int c=0; long m = (t==0)?(r|b):p;
        for (int i=0; i<36; i++) {
            if (((m>>i)&1)==0) continue;
            for (int j=i*5; k[j]!=-1; j++) {
                if (((m>>k[j])&1)==0) { f[c]=i; to[c]=k[j]; c++; }
            }
        }
        return c;
    }
}


class BbUtils {
    private static final int[] table = new int[1 << 18];
    public static void prepare() { for (int i=0; i<(1<<18); i++) table[i] = Integer.bitCount(i); }
    public static int bitCount(long x) { return table[(int)(x & 0x3FFFF)] + table[(int)((x >>> 18) & 0x3FFFF)]; }
}

class MoveCommand {
    public int y, x, dir;
    public MoveCommand() { this.y = -1; }
    public MoveCommand(int y, int x, int d) { this.y=y; this.x=x; this.dir=d; }
    public boolean isValid() { return y != -1; }
}

class Pair<F, S> {
    public F first; public S second;
    public Pair(F f, S s) { this.first=f; this.second=s; }
}

