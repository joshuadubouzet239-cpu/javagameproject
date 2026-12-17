import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Random;

/**
 * Echo Path - A Java 2D Top-Down Adventure Game
 * Joshua Dubouzet · ICT 11 · Computer Programming (Java)
 * STI College Cagayan de Oro · December 2026
 *
 * Pure Java (Swing + Graphics2D). No external libraries or image files.
 */
public class EchoPath extends JPanel implements ActionListener, KeyListener {

    // Game constants
    private static final int TILE = 40;
    private static final int COLS = 16;
    private static final int ROWS = 12;
    private static final int WIDTH = COLS * TILE;
    private static final int HEIGHT = ROWS * TILE;
    private static final int FPS = 60;
    private static final int DELAY = 1000 / FPS;

    // States
    private enum State { TITLE, PLAYING, TALKING, WIN, LOSE }
    private State state = State.TITLE;

    // Tile types
    private static final int EMPTY = 0;
    private static final int TREE = 1;
    private static final int WATER = 2;
    private static final int STONE = 3;

    // Maps (3 areas)
    private int[][][] maps = new int[3][ROWS][COLS];
    private int currentArea = 0;

    // Player
    private double px, py;
    private int hearts = 3;
    private int maxHearts = 3;
    private int invuln = 0;
    private int direction = 0; // 0 right, 1 left, 2 up, 3 down
    private boolean moving = false;

    // Score & progression
    private int score = 0;
    private int echoesCollected = 0;
    private int echoesNeeded = 0;
    private boolean portalOpen = false;
    private boolean spellUnlocked = false;
    private int defeatedEnemies = 0;
    private Boss boss;
    private int attackCooldown = 0;

    // Objects
    private ArrayList<Echo> echoes = new ArrayList<>();
    private ArrayList<Slime> slimes = new ArrayList<>();
    private ArrayList<Bolt> bolts = new ArrayList<>();
    private NPC npc;

    // Input
    private boolean[] keys = new boolean[256];
    private boolean spacePressed = false;
    private boolean ePressed = false;

    // Dialogue
    private String[] dialogueLines;
    private int dialogueIndex = 0;

    // Timer
    private Timer timer;

    // Random
    private Random rand = new Random();

    public EchoPath() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(new Color(30, 40, 50));
        setFocusable(true);
        addKeyListener(this);

        initMaps();
        loadArea(0);

        timer = new Timer(DELAY, this);
        timer.start();
    }

    private void initMaps() {
        // Area 0: Sunlit Meadow
        int[][] meadow = {
            {1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,1,0,0,0,0,0,1,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,1,0,0,0,0,0,0,0,0,0,1,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,1,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,1,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1}
        };
        maps[0] = meadow;

        // Area 1: Whispering Forest
        int[][] forest = {
            {1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1},
            {1,0,0,1,0,0,0,1,0,0,0,0,1,0,0,1},
            {1,0,1,1,0,1,0,1,0,1,0,0,1,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,1,0,1,0,1,0,1,0,1,0,1,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,1,0,0,1,0,0,1,0,0,1,0,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,1,0,1,0,1,0,1,0,1,0,1,0,0,1},
            {1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1},
            {1,0,0,0,1,0,0,0,1,0,0,0,1,0,0,1},
            {1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1}
        };
        maps[1] = forest;

        // Area 2: Ruins of the Old Hero
        int[][] ruins = {
            {3,3,3,3,3,3,3,3,3,3,3,3,3,3,3,3},
            {3,0,0,0,3,0,0,0,0,0,3,0,0,0,0,3},
            {3,0,3,0,0,0,3,0,0,3,0,0,3,0,0,3},
            {3,0,0,0,0,0,0,0,0,0,0,0,0,0,0,3},
            {3,0,3,0,3,0,0,0,0,0,3,0,3,0,0,3},
            {3,0,0,0,0,0,0,3,0,0,0,0,0,0,0,3},
            {3,0,0,3,0,0,0,0,0,0,0,3,0,0,0,3},
            {3,0,0,0,0,0,0,0,0,0,0,0,0,0,0,3},
            {3,0,3,0,0,3,0,0,3,0,0,3,0,0,0,3},
            {3,0,0,0,0,0,0,0,0,0,0,0,0,0,0,3},
            {3,0,0,0,3,0,0,0,3,0,0,0,3,0,0,3},
            {3,3,3,3,3,3,3,3,3,3,3,3,3,3,3,3}
        };
        maps[2] = ruins;
    }

    private void loadArea(int area) {
        currentArea = area;
        echoes.clear();
        slimes.clear();
        bolts.clear();
        portalOpen = false;
        echoesCollected = 0;
        boss = null;
        attackCooldown = 0;

        // Spawn player near top-left
        px = 2 * TILE + TILE / 2.0;
        py = 2 * TILE + TILE / 2.0;
        hearts = maxHearts;
        invuln = 0;

        // Area-specific content
        if (area == 0) { // Sunlit Meadow
            echoesNeeded = 3;
            addEcho(5, 3);
            addEcho(10, 6);
            addEcho(7, 9);
            addSlime(8, 4, 1.0);
            addSlime(4, 7, 1.0);
            npc = new NPC(12, 3, new String[]{
                "Welcome, young mage.",
                "Collect the Echoes to open the path.",
                "Beware the slimes!"
            });
        } else if (area == 1) { // Whispering Forest
            echoesNeeded = 4;
            addEcho(3, 2);
            addEcho(7, 5);
            addEcho(11, 3);
            addEcho(6, 9);
            addSlime(4, 4, 1.6);
            addSlime(9, 7, 1.6);
            addSlime(6, 2, 1.6);
            npc = new NPC(13, 8, new String[]{
                "The forest whispers of the old hero.",
                "More Echoes hide among the trees.",
                "Stay sharp."
            });
        } else { // Ruins
            echoesNeeded = 4;
            addEcho(2, 4);
            addEcho(8, 2);
            addEcho(5, 8);
            addEcho(11, 6);
            addSlime(3, 5, 2.4);
            addSlime(7, 3, 2.4);
            addSlime(10, 7, 2.4);
            addSlime(6, 9, 2.4);
            addSlime(9, 4, 2.4);
            boss = new Boss(8 * TILE + TILE / 2.0, 6 * TILE + TILE / 2.0);
            npc = new NPC(4, 10, new String[]{
                "The ruins remember.",
                "Gather the last Echoes.",
                "The path ends here."
            });
        }
    }

    private void addEcho(int tx, int ty) {
        echoes.add(new Echo(tx * TILE + TILE / 2.0, ty * TILE + TILE / 2.0));
    }

    private void addSlime(int tx, int ty, double speed) {
        slimes.add(new Slime(tx * TILE + TILE / 2.0, ty * TILE + TILE / 2.0, speed));
    }

    private boolean isSolid(int tx, int ty) {
        if (tx < 0 || ty < 0 || tx >= COLS || ty >= ROWS) return true;
        int t = maps[currentArea][ty][tx];
        return t == TREE || t == WATER || t == STONE;
    }

    private boolean collides(double x, double y, double r) {
        int tx1 = (int) ((x - r) / TILE);
        int ty1 = (int) ((y - r) / TILE);
        int tx2 = (int) ((x + r) / TILE);
        int ty2 = (int) ((y + r) / TILE);
        for (int ty = ty1; ty <= ty2; ty++) {
            for (int tx = tx1; tx <= tx2; tx++) {
                if (isSolid(tx, ty)) return true;
            }
        }
        return false;
    }

    private void update() {
        if (state == State.PLAYING) {
            updatePlayer();
            updateSlimes();
            updateBoss();
            updateBolts();
            checkEchoes();
            checkPortal();
            if (attackCooldown > 0) attackCooldown--;
            if (invuln > 0) invuln--;
            if (hearts <= 0) state = State.LOSE;
        }
    }

    private void updatePlayer() {
        double speed = 3.2;
        double dx = 0, dy = 0;
        if (keys[KeyEvent.VK_LEFT] || keys[KeyEvent.VK_A]) { dx -= speed; direction = 1; }
        if (keys[KeyEvent.VK_RIGHT] || keys[KeyEvent.VK_D]) { dx += speed; direction = 0; }
        if (keys[KeyEvent.VK_UP] || keys[KeyEvent.VK_W]) { dy -= speed; direction = 2; }
        if (keys[KeyEvent.VK_DOWN] || keys[KeyEvent.VK_S]) { dy += speed; direction = 3; }

        moving = (dx != 0 || dy != 0);
        if (moving) {
            double nx = px + dx;
            if (!collides(nx, py, 12)) px = nx;
            double ny = py + dy;
            if (!collides(px, ny, 12)) py = ny;
        }

        // Magic
        if (spacePressed) {
            spacePressed = false;
            double bx = px, by = py;
            double bdx = 0, bdy = 0;
            switch (direction) {
                case 0: bdx = 8; break;
                case 1: bdx = -8; break;
                case 2: bdy = -8; break;
                case 3: bdy = 8; break;
            }
            if (attackCooldown == 0) {
                bolts.add(new Bolt(bx, by, bdx * (spellUnlocked ? 1.25 : 1.0),
                        bdy * (spellUnlocked ? 1.25 : 1.0), spellUnlocked));
                attackCooldown = spellUnlocked ? 14 : 22;
            }
        }

        // Talk
        if (ePressed && npc != null) {
            ePressed = false;
            double dist = Math.hypot(px - npc.x, py - npc.y);
            if (dist < TILE * 1.2) {
                dialogueLines = npc.lines;
                dialogueIndex = 0;
                state = State.TALKING;
            }
        }
    }

    private void updateSlimes() {
        for (Slime s : slimes) {
            if (!s.alive) continue;
            // Simple AI: wander or chase lightly
            double dx = px - s.x;
            double dy = py - s.y;
            double dist = Math.hypot(dx, dy);
            if (dist > 0) {
                dx /= dist; dy /= dist;
            }
            double nx = s.x + dx * s.speed;
            double ny = s.y + dy * s.speed;
            if (!collides(nx, s.y, 10)) s.x = nx;
            if (!collides(s.x, ny, 10)) s.y = ny;

            // Damage player
            if (invuln <= 0 && dist < 18) {
                hearts--;
                invuln = 90; // ~1.5 sec
            }
        }
    }

    private void updateBoss() {
        if (boss == null || !boss.alive) return;
        double dx = px - boss.x;
        double dy = py - boss.y;
        double dist = Math.hypot(dx, dy);
        if (dist > 0) {
            dx /= dist;
            dy /= dist;
        }
        double speed = 1.15;
        double nx = boss.x + dx * speed;
        double ny = boss.y + dy * speed;
        if (!collides(nx, boss.y, 18)) boss.x = nx;
        if (!collides(boss.x, ny, 18)) boss.y = ny;

        if (invuln <= 0 && dist < 30) {
            hearts--;
            invuln = 75;
        }
    }

    private void updateBolts() {
        for (int i = bolts.size() - 1; i >= 0; i--) {
            Bolt b = bolts.get(i);
            b.x += b.dx;
            b.y += b.dy;
            b.life--;
            if (b.life <= 0 || collides(b.x, b.y, b.powerful ? 7 : 4)) {
                bolts.remove(i);
                continue;
            }

            boolean consumed = false;
            for (Slime slime : slimes) {
                if (!slime.alive) continue;
                if (Math.hypot(b.x - slime.x, b.y - slime.y) < 17) {
                    slime.alive = false;
                    score += 20;
                    defeatedEnemies++;
                    if (defeatedEnemies == 1) {
                        spellUnlocked = true;
                    }
                    bolts.remove(i);
                    consumed = true;
                    break;
                }
            }
            if (consumed) continue;

            if (boss != null && boss.alive &&
                    Math.hypot(b.x - boss.x, b.y - boss.y) < 25) {
                boss.health -= b.powerful ? 2 : 1;
                score += 5;
                bolts.remove(i);
                if (boss.health <= 0) {
                    boss.alive = false;
                    score += 250;
                }
            }
        }
    }

    private void checkEchoes() {
        for (int i = echoes.size() - 1; i >= 0; i--) {
            Echo e = echoes.get(i);
            if (!e.collected && Math.hypot(px - e.x, py - e.y) < 16) {
                e.collected = true;
                echoesCollected++;
                score += 10;
                echoes.remove(i);
            }
        }
    }

    private void checkPortal() {
        boolean bossDefeated = currentArea != 2 || boss == null || !boss.alive;
        if (echoesCollected >= echoesNeeded && bossDefeated && !portalOpen) {
            portalOpen = true;
        }
        if (portalOpen) {
            // Portal at bottom-rightish
            double portalX = 13.5 * TILE;
            double portalY = 9.5 * TILE;
            if (Math.hypot(px - portalX, py - portalY) < 20) {
                if (currentArea < 2) {
                    loadArea(currentArea + 1);
                } else {
                    state = State.WIN;
                }
            }
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        update();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (state == State.TITLE) {
            drawTitle(g2);
        } else if (state == State.WIN) {
            drawWin(g2);
        } else if (state == State.LOSE) {
            drawLose(g2);
        } else {
            drawGame(g2);
            if (state == State.TALKING) drawDialogue(g2);
            drawHUD(g2);
        }
    }

    private void drawTitle(Graphics2D g) {
        g.setColor(new Color(20, 30, 40));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(new Color(243, 238, 228));
        g.setFont(new Font("Serif", Font.BOLD, 48));
        g.drawString("ECHO PATH", WIDTH / 2 - 140, 180);
        g.setFont(new Font("SansSerif", Font.PLAIN, 20));
        g.setColor(new Color(196, 165, 116));
        g.drawString("A Java 2D Adventure", WIDTH / 2 - 100, 220);
        g.setColor(new Color(120, 205, 220));
        g.setFont(new Font("SansSerif", Font.BOLD, 15));
        g.drawString("EXPLORE  •  COLLECT  •  MASTER MAGIC  •  DEFEAT THE BOSS",
                WIDTH / 2 - 205, 270);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.PLAIN, 18));
        g.drawString("Press ENTER to begin", WIDTH / 2 - 90, 320);
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        g.setColor(new Color(180, 180, 180));
        g.drawString("Joshua Dubouzet · ICT 11", WIDTH / 2 - 90, 420);
    }

    private void drawWin(Graphics2D g) {
        g.setColor(new Color(20, 40, 30));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(new Color(243, 238, 228));
        g.setFont(new Font("Serif", Font.BOLD, 42));
        g.drawString("PATH COMPLETE", WIDTH / 2 - 150, 180);
        g.setFont(new Font("SansSerif", Font.PLAIN, 22));
        g.setColor(new Color(196, 165, 116));
        g.drawString("Score: " + score, WIDTH / 2 - 50, 240);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.PLAIN, 18));
        g.drawString("Press ENTER to return to title", WIDTH / 2 - 130, 340);
    }

    private void drawLose(Graphics2D g) {
        g.setColor(new Color(40, 20, 20));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(new Color(212, 106, 106));
        g.setFont(new Font("Serif", Font.BOLD, 42));
        g.drawString("GAME OVER", WIDTH / 2 - 120, 180);
        g.setFont(new Font("SansSerif", Font.PLAIN, 22));
        g.setColor(Color.WHITE);
        g.drawString("Score: " + score, WIDTH / 2 - 50, 240);
        g.setFont(new Font("SansSerif", Font.PLAIN, 18));
        g.drawString("Press ENTER to return to title", WIDTH / 2 - 130, 340);
    }

    private void drawGame(Graphics2D g) {
        // Tiles
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) {
                int t = maps[currentArea][y][x];
                Color c;
                if (t == EMPTY) {
                    c = (currentArea == 0) ? new Color(120, 160, 90) :
                        (currentArea == 1) ? new Color(60, 100, 60) :
                        new Color(90, 90, 100);
                } else if (t == TREE) {
                    c = new Color(40, 70, 40);
                } else if (t == WATER) {
                    c = new Color(60, 100, 140);
                } else { // STONE
                    c = new Color(110, 110, 120);
                }
                g.setColor(c);
                g.fillRect(x * TILE, y * TILE, TILE, TILE);
                if (t == TREE) {
                    g.setColor(new Color(30, 50, 30));
                    g.fillOval(x * TILE + 8, y * TILE + 8, TILE - 16, TILE - 16);
                }
            }
        }

        // Echoes
        for (Echo e : echoes) {
            if (!e.collected) {
                g.setColor(new Color(255, 220, 100, 180));
                g.fillOval((int) e.x - 8, (int) e.y - 8, 16, 16);
                g.setColor(new Color(255, 255, 200));
                g.fillOval((int) e.x - 4, (int) e.y - 4, 8, 8);
            }
        }

        // Portal
        if (portalOpen) {
            g.setColor(new Color(100, 180, 255, 150));
            g.fillOval((int) (13.5 * TILE) - 16, (int) (9.5 * TILE) - 16, 32, 32);
            g.setColor(new Color(200, 230, 255));
            g.drawOval((int) (13.5 * TILE) - 16, (int) (9.5 * TILE) - 16, 32, 32);
        }

        // Slimes
        for (Slime s : slimes) {
            if (!s.alive) continue;
            g.setColor(new Color(80, 180, 80));
            g.fillOval((int) s.x - 12, (int) s.y - 10, 24, 20);
            g.setColor(new Color(40, 100, 40));
            g.fillOval((int) s.x - 4, (int) s.y - 6, 4, 4);
            g.fillOval((int) s.x + 2, (int) s.y - 6, 4, 4);
        }

        // Boss
        if (boss != null && boss.alive) {
            g.setColor(new Color(95, 35, 125));
            g.fillOval((int) boss.x - 22, (int) boss.y - 22, 44, 44);
            g.setColor(new Color(190, 90, 230));
            g.fillOval((int) boss.x - 16, (int) boss.y - 17, 32, 30);
            g.setColor(new Color(255, 220, 90));
            g.fillOval((int) boss.x - 10, (int) boss.y - 7, 6, 6);
            g.fillOval((int) boss.x + 4, (int) boss.y - 7, 6, 6);
            g.setColor(Color.BLACK);
            g.fillRect((int) boss.x - 25, (int) boss.y - 34, 50, 6);
            g.setColor(new Color(235, 75, 90));
            g.fillRect((int) boss.x - 25, (int) boss.y - 34,
                    Math.max(0, 50 * boss.health / boss.maxHealth), 6);
        }

        // Bolts
        for (Bolt b : bolts) {
            g.setColor(b.powerful ? new Color(70, 235, 255) : new Color(180, 100, 255));
            int size = b.powerful ? 13 : 8;
            g.fillOval((int) b.x - size / 2, (int) b.y - size / 2, size, size);
            g.setColor(new Color(255, 255, 255, 170));
            g.fillOval((int) b.x - 2, (int) b.y - 2, 4, 4);
        }

        // NPC
        if (npc != null) {
            g.setColor(new Color(180, 140, 90));
            g.fillOval((int) npc.x - 10, (int) npc.y - 14, 20, 20);
            g.setColor(new Color(60, 40, 20));
            g.fillRect((int) npc.x - 6, (int) npc.y + 6, 12, 10);
        }

        // Player (Lyra)
        if (invuln <= 0 || (invuln / 6) % 2 == 0) {
            // Lyra's shadow, flowing robe, face, hair and pointed mage hat
            g.setColor(new Color(0, 0, 0, 65));
            g.fillOval((int) px - 13, (int) py + 13, 26, 8);
            g.setColor(new Color(65, 48, 105));
            g.fillPolygon(new int[]{(int) px - 12, (int) px + 12, (int) px + 9, (int) px - 9},
                          new int[]{(int) py + 2, (int) py + 2, (int) py + 19, (int) py + 19}, 4);
            g.setColor(new Color(220, 170, 190));
            g.fillOval((int) px - 8, (int) py - 15, 16, 18);
            g.setColor(new Color(70, 42, 55));
            g.fillArc((int) px - 9, (int) py - 19, 18, 19, 0, 180);
            g.setColor(new Color(40, 35, 70));
            g.fillPolygon(new int[]{(int) px - 12, (int) px, (int) px + 12},
                          new int[]{(int) py - 13, (int) py - 29, (int) py - 13}, 3);
            g.setColor(new Color(255, 215, 120));
            g.fillOval((int) px - 2, (int) py - 24, 4, 4);
            g.setColor(Color.WHITE);
            g.fillOval((int) px + (direction == 1 ? -5 : 2), (int) py - 8, 3, 3);
        }
    }

    private void drawHUD(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 140));
        g.fillRect(0, 0, WIDTH, 36);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));

        // Hearts
        for (int i = 0; i < maxHearts; i++) {
            g.setColor(i < hearts ? new Color(212, 106, 106) : Color.GRAY);
            g.fillOval(10 + i * 22, 8, 16, 16);
        }

        String areaName = (currentArea == 0) ? "Sunlit Meadow" :
                          (currentArea == 1) ? "Whispering Forest" : "Ruins of the Old Hero";
        g.setColor(Color.WHITE);
        g.drawString(areaName, 90, 22);
        g.drawString("Echoes: " + echoesCollected + "/" + echoesNeeded, 280, 22);
        g.drawString("Score: " + score, 420, 22);
        g.drawString("Spell: " + (spellUnlocked ? "ARCANE BURST" : "Basic Bolt"), 535, 22);

        if (boss != null && boss.alive) {
            g.setColor(new Color(255, 190, 220));
            g.drawString("BOSS: " + boss.health + "/" + boss.maxHealth, 680, 22);
        }
        if (portalOpen) {
            g.setColor(new Color(100, 200, 255));
            g.drawString("Portal Open!", 700, 22);
        }
        g.setColor(new Color(0, 0, 0, 145));
        g.fillRoundRect(8, HEIGHT - 28, 440, 22, 8, 8);
        g.setColor(new Color(235, 235, 245));
        g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g.drawString("WASD / Arrows: Move     SPACE: Cast     E: Talk", 18, HEIGHT - 13);
    }

    private void drawDialogue(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRoundRect(40, HEIGHT - 140, WIDTH - 80, 100, 12, 12);
        g.setColor(new Color(243, 238, 228));
        g.setFont(new Font("SansSerif", Font.PLAIN, 16));
        if (dialogueLines != null && dialogueIndex < dialogueLines.length) {
            g.drawString(dialogueLines[dialogueIndex], 60, HEIGHT - 90);
        }
        g.setFont(new Font("SansSerif", Font.ITALIC, 12));
        g.setColor(new Color(180, 180, 180));
        g.drawString("Press E to continue", 60, HEIGHT - 55);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();
        if (k < keys.length) keys[k] = true;

        if (state == State.TITLE || state == State.WIN || state == State.LOSE) {
            if (k == KeyEvent.VK_ENTER) {
                score = 0;
                defeatedEnemies = 0;
                spellUnlocked = false;
                currentArea = 0;
                loadArea(0);
                state = State.PLAYING;
            }
        } else if (state == State.PLAYING) {
            if (k == KeyEvent.VK_SPACE) spacePressed = true;
            if (k == KeyEvent.VK_E) ePressed = true;
        } else if (state == State.TALKING) {
            if (k == KeyEvent.VK_E) {
                dialogueIndex++;
                if (dialogueIndex >= dialogueLines.length) {
                    state = State.PLAYING;
                }
            }
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        int k = e.getKeyCode();
        if (k < keys.length) keys[k] = false;
    }

    @Override
    public void keyTyped(KeyEvent e) {}

    // Inner classes
    static class Echo {
        double x, y;
        boolean collected = false;
        Echo(double x, double y) { this.x = x; this.y = y; }
    }

    static class Slime {
        double x, y, speed;
        boolean alive = true;
        Slime(double x, double y, double speed) {
            this.x = x; this.y = y; this.speed = speed;
        }
    }

    static class Bolt {
        double x, y, dx, dy;
        int life = 48;
        boolean powerful;
        Bolt(double x, double y, double dx, double dy, boolean powerful) {
            this.x = x; this.y = y; this.dx = dx; this.dy = dy;
            this.powerful = powerful;
        }
    }

    static class Boss {
        double x, y;
        int maxHealth = 12;
        int health = maxHealth;
        boolean alive = true;
        Boss(double x, double y) { this.x = x; this.y = y; }
    }

    static class NPC {
        double x, y;
        String[] lines;
        NPC(int tx, int ty, String[] lines) {
            this.x = tx * TILE + TILE / 2.0;
            this.y = ty * TILE + TILE / 2.0;
            this.lines = lines;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Echo Path");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setResizable(false);
            EchoPath game = new EchoPath();
            frame.add(game);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            game.requestFocusInWindow();
        });
    }
}
