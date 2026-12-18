import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Echo Path - A Java 2D Top-Down Adventure Game  (Rebuilt Edition)
 * Joshua Dubouzet · ICT 11 · Computer Programming (Java)
 * STI College Cagayan de Oro · December 2026
 *
 * Pure Java (Swing + Java2D + javax.sound). No external libraries or image files:
 * every tile, sprite, glow and sound effect is generated in code.
 *
 * What's new in this rebuild
 *  - Painted tile art (grass, trees, ruins, water) cached per area
 *  - Animated mage / slimes / boss / NPC sprites, shadows and depth sorting
 *  - Dynamic lighting, glow, ambient fireflies, particles, screen shake
 *  - Polished HUD (hearts, echo gems, spell cooldown, boss bar, objective)
 *  - Cinematic title, area banners, fades, typewriter dialogue, pause menu
 *  - 8-direction aiming, hold-to-cast, knockback, slime hop AI, retry-from-area
 *  - Generated sound effects (press M to mute)
 *  - Window can be resized: the game scales and letterboxes itself
 */
public class EchoPath extends JPanel implements ActionListener, KeyListener {

    // ------------------------------------------------------------------ constants
    static final int TILE = 48, COLS = 16, ROWS = 12;
    static final int W = COLS * TILE, H = ROWS * TILE;          // 768 x 576 logical pixels
    static final double STEP_NS = 1_000_000_000.0 / 60.0;
    static final int MAX_HEARTS = 3;

    enum State { TITLE, PLAYING, TALKING, PAUSED, WIN, LOSE }

    // palette
    static final Color GOLD = new Color(240, 200, 120);
    static final Color CREAM = new Color(243, 238, 228);
    static final Color CYAN = new Color(110, 220, 240);
    static final Color RED = new Color(226, 84, 98);
    static final Color VIOLET = new Color(176, 120, 255);
    static final Color MUTED = new Color(160, 168, 190);

    // fonts
    static final Font F_TITLE = new Font(Font.SERIF, Font.BOLD, 78);
    static final Font F_H1 = new Font(Font.SERIF, Font.BOLD, 40);
    static final Font F_H2 = new Font(Font.SERIF, Font.BOLD, 18);
    static final Font F_UI = new Font(Font.SANS_SERIF, Font.BOLD, 14);
    static final Font F_SM = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    static final Font F_TINY = new Font(Font.SANS_SERIF, Font.BOLD, 10);
    static final Font F_NUM = new Font(Font.MONOSPACED, Font.BOLD, 24);
    static final Font F_TEXT = new Font(Font.SANS_SERIF, Font.PLAIN, 17);

    // ------------------------------------------------------------------ level data
    static final String[] MEADOW = {
        "TTTTTTTTTTTTTTTT",
        "T..............T",
        "T...T.....T....T",
        "T..f.......f...T",
        "T.T.........T..T",
        "T....p.........T",
        "T....T...WW....T",
        "T..f.....WW.T..T",
        "T..............T",
        "T.........f....T",
        "T..............T",
        "TTTTTTTTTTTTTTTT"
    };
    static final String[] FOREST = {
        "TTTTTTTTTTTTTTTT",
        "T..T...T....T..T",
        "T.....T..T.....T",
        "T..T.......T...T",
        "T....T..T......T",
        "T.T.......T..T.T",
        "T......T.......T",
        "T..T.....T..T..T",
        "T.....T......T.T",
        "T.T......T.....T",
        "T....T.....T...T",
        "TTTTTTTTTTTTTTTT"
    };
    static final String[] RUINS = {
        "SSSSSSSSSSSSSSSS",
        "S..............S",
        "S.SS........SS.S",
        "S.S..........S.S",
        "S......SS......S",
        "S..W...SS...W..S",
        "S..W........W..S",
        "S......SS......S",
        "S.S..........S.S",
        "S.SS........SS.S",
        "S..............S",
        "SSSSSSSSSSSSSSSS"
    };

    static final class Area {
        final String name, subtitle, npcName;
        final String[] map, npcLines;
        final int need, portalX, portalY, npcX, npcY, darkEdge, lightRadius;
        final int[][] echoes, slimes;
        final double slimeSpeed;
        final boolean boss;
        final Color npcColor, tint, dark;

        Area(String name, String subtitle, String[] map, int need, int[] portal, int[][] echoes,
             int[][] slimes, double slimeSpeed, boolean boss, int[] npcPos, String npcName,
             Color npcColor, String[] npcLines, Color tint, Color dark, int darkEdge, int lightRadius) {
            this.name = name; this.subtitle = subtitle; this.map = map; this.need = need;
            this.portalX = portal[0]; this.portalY = portal[1];
            this.echoes = echoes; this.slimes = slimes; this.slimeSpeed = slimeSpeed; this.boss = boss;
            this.npcX = npcPos[0]; this.npcY = npcPos[1]; this.npcName = npcName;
            this.npcColor = npcColor; this.npcLines = npcLines;
            this.tint = tint; this.dark = dark; this.darkEdge = darkEdge; this.lightRadius = lightRadius;
        }
    }

    static final Area[] AREAS = {
        new Area("Sunlit Meadow", "Gather the Echoes", MEADOW, 3, new int[]{13, 9},
            new int[][]{{5, 3}, {12, 6}, {7, 9}}, new int[][]{{8, 4}, {4, 7}}, 1.2, false,
            new int[]{12, 3}, "Old Wanderer", new Color(88, 140, 200),
            new String[]{"Welcome, young mage.", "Collect the Echoes to open the path.", "Beware the slimes!"},
            new Color(255, 214, 140, 24), new Color(18, 28, 60), 60, 600),
        new Area("Whispering Forest", "Something stirs between the trees", FOREST, 4, new int[]{13, 9},
            new int[][]{{3, 2}, {7, 5}, {10, 3}, {6, 9}}, new int[][]{{4, 4}, {8, 7}, {7, 2}}, 1.9, false,
            new int[]{14, 8}, "Forest Spirit", new Color(90, 180, 130),
            new String[]{"The forest whispers of the old hero.", "More Echoes hide among the trees.", "Stay sharp."},
            new Color(60, 200, 150, 14), new Color(2, 12, 10), 175, 470),
        new Area("Ruins of the Old Hero", "The path ends here", RUINS, 4, new int[]{13, 10},
            new int[][]{{2, 4}, {8, 2}, {5, 8}, {11, 6}}, new int[][]{{4, 5}, {7, 3}, {10, 7}, {6, 9}, {9, 4}}, 2.6, true,
            new int[]{4, 10}, "Echo of the Hero", new Color(190, 160, 235),
            new String[]{"The ruins remember.", "Gather the last Echoes.", "The path ends here."},
            new Color(120, 90, 255, 16), new Color(8, 4, 22), 190, 450)
    };

    // ------------------------------------------------------------------ entities
    static final class Echo { double x, y, phase; Echo(double x, double y) { this.x = x; this.y = y; phase = Math.random() * 6; } }
    static final class Slime {
        double x, y, speed, hop, wanderAng, eyeX, eyeY; int wanderT; boolean alive = true, chasing;
        Slime(double x, double y, double speed) { this.x = x; this.y = y; this.speed = speed; hop = Math.random() * 6; }
    }
    static final class Bolt {
        double x, y, dx, dy; int life = 55; boolean powerful;
        Bolt(double x, double y, double dx, double dy, boolean p) { this.x = x; this.y = y; this.dx = dx; this.dy = dy; powerful = p; }
    }
    static final class Boss {
        double x, y; int max = 12, health = 12, flash; boolean alive = true;
        Boss(double x, double y) { this.x = x; this.y = y; }
    }
    static final class NPC {
        double x, y; final String name; final String[] lines; final Color color;
        NPC(double x, double y, String name, String[] lines, Color color) { this.x = x; this.y = y; this.name = name; this.lines = lines; this.color = color; }
    }
    static final class Particle { double x, y, vx, vy, grav; int life, max; double size; Color c; }
    static final class Popup { double x, y; String text; int life; Color c; }
    static final class Mote { double x, y, vx, vy, phase, size; }
    static final class DI { double y; Consumer<Graphics2D> fn; DI(double y, Consumer<Graphics2D> fn) { this.y = y; this.fn = fn; } }

    // ------------------------------------------------------------------ game state
    State state = State.TITLE;
    long tick = 0;
    int area = 0;
    final BufferedImage[] layers = new BufferedImage[3];
    final Random rand = new Random();

    double px, py, kbx, kby, aimX = 1, aimY = 0, walkAnim, castAnim;
    int facing = 3, hearts = MAX_HEARTS, invuln, attackCooldown, castMax = 22, dying;
    boolean moving;

    int score, defeated, totalEchoes, hitsTaken, echoesCollected;
    long playTicks;
    boolean spellUnlocked, portalOpen;
    int areaStartScore, areaStartDefeated, areaStartEchoes;
    boolean areaStartSpell;

    Boss boss; NPC npc;
    double bossBar = 1;
    final List<Echo> echoes = new ArrayList<>();
    final List<Slime> slimes = new ArrayList<>();
    final List<Bolt> bolts = new ArrayList<>();
    final List<Particle> particles = new ArrayList<>();
    final List<Popup> popups = new ArrayList<>();
    final List<Mote> motes = new ArrayList<>();
    final List<DI> drawList = new ArrayList<>();

    double shake, hurtFlash;
    int bannerTimer, toastTimer, hintTicks;
    String toastText = "";

    // fade transitions
    int fadeMode = 0; double fadeAlpha = 0; Runnable fadeAction;

    // dialogue
    String[] dlgLines; String dlgName = ""; Color dlgColor = CYAN; int dlgIndex; double dlgTyped;

    // input
    final boolean[] keys = new boolean[256];

    // title scenery
    final double[] starX = new double[110], starY = new double[110], starS = new double[110];

    final Sfx sfx = new Sfx();
    final javax.swing.Timer timer;
    long lastNs = System.nanoTime(); double acc = 0;
    final HashMap<Integer, BufferedImage> glowCache = new HashMap<>();

    // ================================================================== setup
    public EchoPath() {
        setPreferredSize(new Dimension(W, H));
        setBackground(Color.BLACK);
        setOpaque(true);
        setFocusable(true);
        addKeyListener(this);
        addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                Arrays.fill(keys, false);
                if (state == State.PLAYING) state = State.PAUSED;
            }
        });
        for (int i = 0; i < starX.length; i++) {
            starX[i] = rand.nextDouble() * W; starY[i] = rand.nextDouble() * H * 0.75; starS[i] = 0.6 + rand.nextDouble() * 1.6;
        }
        for (int i = 0; i < 3; i++) layers[i] = buildLayer(i);
        loadArea(0);
        timer = new javax.swing.Timer(8, this);
        timer.start();
    }

    static double cx(int t) { return t * TILE + TILE / 2.0; }

    // ================================================================== tile helpers
    static char tileAt(Area a, int tx, int ty) {
        if (tx < 0 || ty < 0 || tx >= COLS || ty >= ROWS) return 'T';
        return a.map[ty].charAt(tx);
    }
    static boolean solidChar(char c) { return c == 'T' || c == 'S' || c == 'W'; }
    boolean isSolid(int tx, int ty) { return solidChar(tileAt(AREAS[area], tx, ty)); }
    boolean blocksBolt(double x, double y) {
        char c = tileAt(AREAS[area], (int) Math.floor(x / TILE), (int) Math.floor(y / TILE));
        return c == 'T' || c == 'S';
    }
    boolean collides(double x, double y, double r) {
        int tx1 = (int) Math.floor((x - r) / TILE), ty1 = (int) Math.floor((y - r) / TILE);
        int tx2 = (int) Math.floor((x + r) / TILE), ty2 = (int) Math.floor((y + r) / TILE);
        for (int ty = ty1; ty <= ty2; ty++)
            for (int tx = tx1; tx <= tx2; tx++)
                if (isSolid(tx, ty)) return true;
        return false;
    }

    // ================================================================== area loading / game flow
    void loadArea(int ai) {
        area = ai;
        Area a = AREAS[ai];
        echoes.clear(); slimes.clear(); bolts.clear(); particles.clear(); popups.clear();
        portalOpen = false; echoesCollected = 0; boss = null; attackCooldown = 0;
        px = cx(1); py = cx(3); kbx = kby = 0; hearts = MAX_HEARTS; invuln = 0; dying = 0;
        hurtFlash = 0; shake = 0; facing = 3; aimX = 0; aimY = 1;
        for (int[] e : a.echoes) echoes.add(new Echo(cx(e[0]), cx(e[1])));
        for (int[] s : a.slimes) slimes.add(new Slime(cx(s[0]), cx(s[1]), a.slimeSpeed));
        if (a.boss) { boss = new Boss(cx(8), cx(6)); bossBar = 1; }
        npc = new NPC(cx(a.npcX), cx(a.npcY), a.npcName, a.npcLines, a.npcColor);
        areaStartScore = score; areaStartSpell = spellUnlocked; areaStartDefeated = defeated; areaStartEchoes = totalEchoes;
        bannerTimer = 150; toastTimer = 0;
        initAmbient();
    }

    void startGame() {
        score = 0; defeated = 0; totalEchoes = 0; hitsTaken = 0; playTicks = 0; spellUnlocked = false;
        loadArea(0);
        state = State.PLAYING;
        hintTicks = 900;
        fadeMode = 2; fadeAlpha = 1;
        sfx.play("portal");
    }

    void retryArea() {
        score = areaStartScore; spellUnlocked = areaStartSpell; defeated = areaStartDefeated; totalEchoes = areaStartEchoes;
        loadArea(area);
        state = State.PLAYING;
        fadeMode = 2; fadeAlpha = 1;
    }

    void startTransition(Runnable action) {
        fadeMode = 1; fadeAlpha = 0; fadeAction = action;
    }

    void toast(String s) { toastText = s; toastTimer = 200; }

    void initAmbient() {
        motes.clear();
        for (int i = 0; i < 32; i++) {
            Mote m = new Mote();
            m.x = rand.nextDouble() * W; m.y = rand.nextDouble() * H;
            m.phase = rand.nextDouble() * 6.28; m.size = 10 + rand.nextDouble() * 14;
            m.vx = (rand.nextDouble() - 0.5) * 0.3;
            m.vy = area == 2 ? -0.15 - rand.nextDouble() * 0.3 : (rand.nextDouble() - 0.5) * 0.25;
            motes.add(m);
        }
    }

    // ================================================================== update
    @Override
    public void actionPerformed(ActionEvent e) {
        long now = System.nanoTime();
        acc += now - lastNs; lastNs = now;
        if (acc > STEP_NS * 5) acc = STEP_NS * 5;
        while (acc >= STEP_NS) { update(); acc -= STEP_NS; }
        repaint();
    }

    void update() {
        tick++;
        updateParticles();
        updatePopups();
        for (Mote m : motes) {
            m.x += m.vx + Math.sin(tick * 0.02 + m.phase) * 0.25;
            m.y += m.vy + Math.cos(tick * 0.017 + m.phase) * 0.18;
            if (m.x < -20) m.x = W + 20; if (m.x > W + 20) m.x = -20;
            if (m.y < -20) m.y = H + 20; if (m.y > H + 20) m.y = -20;
        }
        if (shake > 0.4) shake *= 0.88; else shake = 0;
        if (hurtFlash > 0) hurtFlash = Math.max(0, hurtFlash - 0.025);
        if (toastTimer > 0) toastTimer--;
        if (castAnim > 0) castAnim -= 0.08;

        if (fadeMode == 1) {
            fadeAlpha += 0.045;
            if (fadeAlpha >= 1) { fadeAlpha = 1; if (fadeAction != null) fadeAction.run(); fadeAction = null; fadeMode = 2; }
        } else if (fadeMode == 2) {
            fadeAlpha -= 0.04;
            if (fadeAlpha <= 0) { fadeAlpha = 0; fadeMode = 0; }
        }

        switch (state) {
            case PLAYING:
                if (fadeMode == 1) break;
                updateGameplay();
                break;
            case TALKING: {
                String line = dlgLines[dlgIndex];
                if (dlgTyped < line.length()) {
                    dlgTyped = Math.min(line.length(), dlgTyped + 0.6);
                    if (tick % 4 == 0) sfx.play("talk");
                }
                break;
            }
            case WIN:
                if (tick % 2 == 0) {
                    Color[] cs = {GOLD, CYAN, VIOLET, new Color(255, 140, 170), new Color(150, 230, 150)};
                    Particle p = spawn(rand.nextDouble() * W, -10, (rand.nextDouble() - 0.5) * 1.2, 1 + rand.nextDouble() * 1.8,
                        0.01, 260, 2.5 + rand.nextDouble() * 2.5, cs[rand.nextInt(cs.length)]);
                    if (p != null) p.max = 260;
                }
                break;
            default: break;
        }
    }

    void updateGameplay() {
        playTicks++;
        if (hintTicks > 0) hintTicks--;
        if (bannerTimer > 0) bannerTimer--;
        if (dying > 0) {
            dying--;
            if (dying == 0) { state = State.LOSE; sfx.play("lose"); }
            return;
        }
        updatePlayer();
        updateSlimes();
        updateBoss();
        updateBolts();
        checkEchoes();
        checkPortal();
        if (attackCooldown > 0) attackCooldown--;
        if (invuln > 0) invuln--;
        if (boss != null) bossBar += ((boss.alive ? boss.health / (double) boss.max : 0) - bossBar) * 0.1;
        if (hearts <= 0 && dying == 0) {
            dying = 75;
            burst(px, py, 40, VIOLET, 5, 4, 60, 0.05);
            burst(px, py, 20, CREAM, 3, 3, 50, 0.02);
            shake = 14;
            sfx.play("hit");
        }
    }

    void updatePlayer() {
        double ax = 0, ay = 0;
        if (keys[KeyEvent.VK_LEFT] || keys[KeyEvent.VK_A]) ax -= 1;
        if (keys[KeyEvent.VK_RIGHT] || keys[KeyEvent.VK_D]) ax += 1;
        if (keys[KeyEvent.VK_UP] || keys[KeyEvent.VK_W]) ay -= 1;
        if (keys[KeyEvent.VK_DOWN] || keys[KeyEvent.VK_S]) ay += 1;
        moving = ax != 0 || ay != 0;
        if (moving) {
            double len = Math.hypot(ax, ay); ax /= len; ay /= len;
            aimX = ax; aimY = ay;
            if (ax != 0) facing = ax > 0 ? 0 : 1; else facing = ay < 0 ? 2 : 3;
            movePlayer(ax * 3.7, ay * 3.7);
            walkAnim += 0.28;
            if (tick % 14 == 0) spawn(px + (rand.nextDouble() - 0.5) * 8, py + 17, 0, -0.2, 0, 22, 2.2, new Color(255, 255, 255, 120));
        }
        if (Math.abs(kbx) > 0.05 || Math.abs(kby) > 0.05) {
            movePlayer(kbx, kby); kbx *= 0.82; kby *= 0.82;
        }
        if (keys[KeyEvent.VK_SPACE]) castSpell();
    }

    void movePlayer(double dx, double dy) {
        if (!collides(px + dx, py, 13)) px += dx;
        if (!collides(px, py + dy, 13)) py += dy;
    }

    void castSpell() {
        if (attackCooldown > 0) return;
        double sp = spellUnlocked ? 11.5 : 9.5;
        double ox = px + aimX * 18, oy = py - 6 + aimY * 18;
        bolts.add(new Bolt(ox, oy, aimX * sp, aimY * sp, spellUnlocked));
        attackCooldown = castMax = spellUnlocked ? 14 : 22;
        castAnim = 1;
        burst(ox, oy, 6, spellUnlocked ? CYAN : VIOLET, 2.2, 2.5, 18, 0);
        sfx.play(spellUnlocked ? "burst" : "cast");
    }

    void damagePlayer(double fx, double fy, int iframes, double kb) {
        if (invuln > 0 || dying > 0) return;
        hearts--; hitsTaken++;
        invuln = iframes; hurtFlash = 1; shake = 9;
        double ang = Math.atan2(py - fy, px - fx);
        kbx = Math.cos(ang) * kb; kby = Math.sin(ang) * kb;
        burst(px, py, 14, RED, 3.5, 3, 30, 0.05);
        sfx.play("hit");
    }

    void updateSlimes() {
        Area a = AREAS[area];
        for (Slime s : slimes) {
            if (!s.alive) continue;
            double dx = px - s.x, dy = py - s.y, dist = Math.hypot(dx, dy);
            s.hop += 0.09;
            double hopMul = 0.4 + 1.9 * Math.max(0, Math.sin(s.hop));
            double vx, vy;
            s.chasing = dist < 340;
            if (s.chasing && dist > 0) {
                vx = dx / dist * s.speed * hopMul; vy = dy / dist * s.speed * hopMul;
            } else {
                if (--s.wanderT <= 0) { s.wanderAng = rand.nextDouble() * Math.PI * 2; s.wanderT = 60 + rand.nextInt(90); }
                vx = Math.cos(s.wanderAng) * s.speed * 0.4 * hopMul; vy = Math.sin(s.wanderAng) * s.speed * 0.4 * hopMul;
            }
            for (Slime o : slimes) {                       // don't stack on each other
                if (o == s || !o.alive) continue;
                double ox = s.x - o.x, oy = s.y - o.y, od = Math.hypot(ox, oy);
                if (od > 0 && od < 26) { vx += ox / od * 0.6; vy += oy / od * 0.6; }
            }
            if (!collides(s.x + vx, s.y, 13)) s.x += vx; else s.wanderAng += Math.PI * 0.7;
            if (!collides(s.x, s.y + vy, 13)) s.y += vy; else s.wanderAng += Math.PI * 0.7;
            if (dist > 0) { s.eyeX = dx / dist; s.eyeY = dy / dist; }
            if (dist < 25) damagePlayer(s.x, s.y, 90, 7);
        }
    }

    void updateBoss() {
        if (boss == null || !boss.alive) return;
        if (boss.flash > 0) boss.flash--;
        double dx = px - boss.x, dy = py - boss.y, dist = Math.hypot(dx, dy);
        if (dist > 0) { dx /= dist; dy /= dist; }
        double speed = boss.health <= boss.max / 2 ? 1.75 : 1.4;
        if (!collides(boss.x + dx * speed, boss.y, 20)) boss.x += dx * speed;
        if (!collides(boss.x, boss.y + dy * speed, 20)) boss.y += dy * speed;
        if (tick % 6 == 0) spawn(boss.x + (rand.nextDouble() - 0.5) * 30, boss.y + 10, 0, -0.5, 0, 30, 3,
            boss.health <= boss.max / 2 ? new Color(255, 90, 110) : VIOLET);
        if (dist < 40) damagePlayer(boss.x, boss.y, 75, 9);
    }

    void updateBolts() {
        for (int i = bolts.size() - 1; i >= 0; i--) {
            Bolt b = bolts.get(i);
            b.x += b.dx; b.y += b.dy; b.life--;
            Color bc = b.powerful ? CYAN : VIOLET;
            spawn(b.x + (rand.nextDouble() - 0.5) * 4, b.y + (rand.nextDouble() - 0.5) * 4, 0, 0, 0, 16, b.powerful ? 4 : 3, bc);
            if (b.life <= 0 || blocksBolt(b.x, b.y)) {
                burst(b.x - b.dx * 0.5, b.y - b.dy * 0.5, 8, bc, 2.5, 3, 20, 0);
                bolts.remove(i); continue;
            }
            boolean used = false;
            for (Slime s : slimes) {
                if (!s.alive || Math.hypot(b.x - s.x, b.y - s.y) > 19) continue;
                s.alive = false; score += 20; defeated++;
                burst(s.x, s.y, 22, new Color(110, 230, 110), 4, 4, 34, 0.08);
                burst(s.x, s.y, 8, CREAM, 3, 2.5, 24, 0);
                popup(s.x, s.y - 20, "+20", new Color(160, 255, 160));
                shake = Math.max(shake, 4); sfx.play("slime");
                if (!spellUnlocked) {
                    spellUnlocked = true;
                    toast("New spell unlocked: ARCANE BURST");
                    sfx.play("echo");
                }
                bolts.remove(i); used = true; break;
            }
            if (used) continue;
            if (boss != null && boss.alive && Math.hypot(b.x - boss.x, b.y - boss.y) < 30) {
                boss.health -= b.powerful ? 2 : 1; boss.flash = 6; score += 5;
                burst(b.x, b.y, 12, b.powerful ? CYAN : VIOLET, 4, 3, 24, 0.03);
                popup(boss.x, boss.y - 38, b.powerful ? "-2" : "-1", CREAM);
                shake = Math.max(shake, 5); sfx.play("boss");
                bolts.remove(i);
                if (boss.health <= 0) {
                    boss.alive = false; score += 250;
                    burst(boss.x, boss.y, 70, VIOLET, 7, 5, 70, 0.04);
                    burst(boss.x, boss.y, 40, GOLD, 5, 4, 60, 0.02);
                    popup(boss.x, boss.y - 20, "+250", GOLD);
                    shake = 16; toast("The Echo Guardian falls!");
                    sfx.play("win");
                }
            }
        }
    }

    void checkEchoes() {
        for (int i = echoes.size() - 1; i >= 0; i--) {
            Echo e = echoes.get(i);
            if (Math.hypot(px - e.x, py - e.y) < 24) {
                echoes.remove(i); echoesCollected++; totalEchoes++; score += 10;
                burst(e.x, e.y, 20, GOLD, 4, 3.5, 36, -0.02);
                popup(e.x, e.y - 20, "+10", GOLD);
                sfx.play("echo");
            }
        }
    }

    void checkPortal() {
        Area a = AREAS[area];
        boolean bossDown = !a.boss || boss == null || !boss.alive;
        if (!portalOpen && echoesCollected >= a.need && bossDown) {
            portalOpen = true;
            burst(cx(a.portalX), cx(a.portalY), 40, CYAN, 4, 3.5, 50, -0.03);
            toast("The portal has opened!");
            sfx.play("portal");
        }
        if (portalOpen && fadeMode == 0) {
            if (Math.hypot(px - cx(a.portalX), py - cx(a.portalY)) < 28) {
                sfx.play("portal");
                final int next = area + 1;
                if (next < AREAS.length) startTransition(() -> loadArea(next));
                else startTransition(() -> { state = State.WIN; particles.clear(); sfx.play("win"); });
            }
        }
    }

    // ------------------------------------------------------------------ particles
    Particle spawn(double x, double y, double vx, double vy, double grav, int life, double size, Color c) {
        if (particles.size() > 700) return null;
        Particle p = new Particle();
        p.x = x; p.y = y; p.vx = vx; p.vy = vy; p.grav = grav; p.life = p.max = Math.max(1, life); p.size = size; p.c = c;
        particles.add(p);
        return p;
    }
    void burst(double x, double y, int n, Color c, double spd, double size, int life, double grav) {
        for (int i = 0; i < n; i++) {
            double ang = rand.nextDouble() * Math.PI * 2, sp = rand.nextDouble() * spd;
            spawn(x, y, Math.cos(ang) * sp, Math.sin(ang) * sp, grav, life / 2 + rand.nextInt(Math.max(1, life / 2)), size * (0.5 + rand.nextDouble() * 0.8), c);
        }
    }
    void updateParticles() {
        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.x += p.vx; p.y += p.vy; p.vy += p.grav; p.vx *= 0.985;
            if (--p.life <= 0) particles.remove(i);
        }
    }
    void popup(double x, double y, String t, Color c) {
        Popup p = new Popup(); p.x = x; p.y = y; p.text = t; p.life = 50; p.c = c; popups.add(p);
    }
    void updatePopups() {
        for (int i = popups.size() - 1; i >= 0; i--) {
            Popup p = popups.get(i); p.y -= 0.7; if (--p.life <= 0) popups.remove(i);
        }
    }

    // ================================================================== input
    @Override public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();
        if (k >= 0 && k < keys.length) {
            boolean was = keys[k]; keys[k] = true;
            if (!was) onKeyDown(k);
        }
    }
    @Override public void keyReleased(KeyEvent e) { int k = e.getKeyCode(); if (k >= 0 && k < keys.length) keys[k] = false; }
    @Override public void keyTyped(KeyEvent e) {}

    void onKeyDown(int k) {
        if (k == KeyEvent.VK_M) { sfx.muted = !sfx.muted; if (state != State.TITLE) toast(sfx.muted ? "Sound off" : "Sound on"); }
        switch (state) {
            case TITLE:
                if (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_SPACE) startGame();
                break;
            case PLAYING:
                if (k == KeyEvent.VK_E) tryTalk();
                else if (k == KeyEvent.VK_P || k == KeyEvent.VK_ESCAPE) state = State.PAUSED;
                break;
            case TALKING:
                if (k == KeyEvent.VK_E || k == KeyEvent.VK_ENTER || k == KeyEvent.VK_SPACE) advanceDialogue();
                break;
            case PAUSED:
                if (k == KeyEvent.VK_P || k == KeyEvent.VK_ESCAPE || k == KeyEvent.VK_ENTER) state = State.PLAYING;
                else if (k == KeyEvent.VK_Q) state = State.TITLE;
                break;
            case WIN:
                if (k == KeyEvent.VK_ENTER) startGame();
                else if (k == KeyEvent.VK_ESCAPE) state = State.TITLE;
                break;
            case LOSE:
                if (k == KeyEvent.VK_ENTER) retryArea();
                else if (k == KeyEvent.VK_ESCAPE) state = State.TITLE;
                break;
        }
    }

    boolean nearNpc() { return npc != null && Math.hypot(px - npc.x, py - npc.y) < TILE * 1.7; }

    void tryTalk() {
        if (!nearNpc() || dying > 0) return;
        dlgLines = npc.lines; dlgName = npc.name; dlgColor = npc.color; dlgIndex = 0; dlgTyped = 0;
        state = State.TALKING;
        sfx.play("talk");
    }

    void advanceDialogue() {
        if (dlgTyped < dlgLines[dlgIndex].length()) { dlgTyped = dlgLines[dlgIndex].length(); return; }
        dlgIndex++; dlgTyped = 0;
        if (dlgIndex >= dlgLines.length) state = State.PLAYING;
        else sfx.play("talk");
    }

    // ================================================================== rendering: static tile layers
    BufferedImage buildLayer(int ai) {
        Area a = AREAS[ai];
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Random r = new Random(9100 + ai * 131L);
        for (int ty = 0; ty < ROWS; ty++) for (int tx = 0; tx < COLS; tx++) drawFloor(g, ai, tx, ty, r);
        for (int ty = 0; ty < ROWS; ty++) for (int tx = 0; tx < COLS; tx++) {
            char c = tileAt(a, tx, ty);
            if (c == 'f') drawFlowers(g, tx, ty, r);
            else if (c == 'p') drawPathPatch(g, tx, ty, r);
            else if (c == 'W') drawWaterBase(g, a, tx, ty);
        }
        for (int ty = 0; ty < ROWS; ty++) for (int tx = 0; tx < COLS; tx++) {
            char c = tileAt(a, tx, ty);
            if (c == 'T') drawTree(g, ai, tx, ty, r);
            else if (c == 'S') drawStone(g, tx, ty, r);
        }
        g.dispose();
        return img;
    }

    static Color shade(Color c, int d) {
        return new Color(Math.max(0, Math.min(255, c.getRed() + d)), Math.max(0, Math.min(255, c.getGreen() + d)), Math.max(0, Math.min(255, c.getBlue() + d)));
    }

    void drawFloor(Graphics2D g, int ai, int tx, int ty, Random r) {
        int x = tx * TILE, y = ty * TILE, v = r.nextInt(9) - 4;
        if (ai == 0) {
            g.setColor(shade(new Color(112, 160, 84), v)); g.fillRect(x, y, TILE, TILE);
            if ((tx + ty) % 2 == 0) { g.setColor(new Color(255, 255, 255, 4)); g.fillRect(x, y, TILE, TILE); }
            for (int i = 0; i < 9; i++) {
                int bx = x + r.nextInt(TILE), by = y + 4 + r.nextInt(TILE - 4);
                g.setColor(r.nextBoolean() ? new Color(78, 128, 60, 170) : new Color(150, 200, 110, 150));
                g.drawLine(bx, by, bx + r.nextInt(5) - 2, by - 3 - r.nextInt(4));
            }
        } else if (ai == 1) {
            g.setColor(shade(new Color(46, 84, 54), v)); g.fillRect(x, y, TILE, TILE);
            for (int i = 0; i < 7; i++) {
                int bx = x + r.nextInt(TILE - 6), by = y + r.nextInt(TILE - 4);
                g.setColor(new Color[]{new Color(120, 86, 48, 150), new Color(96, 120, 56, 150), new Color(150, 110, 60, 120)}[r.nextInt(3)]);
                g.fillOval(bx, by, 4 + r.nextInt(4), 3 + r.nextInt(3));
            }
            for (int i = 0; i < 4; i++) {
                int bx = x + r.nextInt(TILE), by = y + 4 + r.nextInt(TILE - 4);
                g.setColor(new Color(30, 60, 38, 180)); g.drawLine(bx, by, bx + r.nextInt(5) - 2, by - 4 - r.nextInt(4));
            }
        } else {
            g.setColor(shade(new Color(76, 78, 96), v)); g.fillRect(x, y, TILE, TILE);
            g.setColor(new Color(0, 0, 0, 60)); g.drawRect(x, y, TILE - 1, TILE - 1);
            g.setColor(new Color(255, 255, 255, 18)); g.drawLine(x + 1, y + 1, x + TILE - 2, y + 1); g.drawLine(x + 1, y + 1, x + 1, y + TILE - 2);
            if (r.nextInt(4) == 0) {
                g.setColor(new Color(20, 20, 34, 140));
                int cxp = x + 6 + r.nextInt(30), cyp = y + 6 + r.nextInt(30);
                g.drawLine(cxp, cyp, cxp + r.nextInt(14) - 7, cyp + 6 + r.nextInt(6));
                g.drawLine(cxp, cyp, cxp + r.nextInt(14) - 7, cyp - 6 - r.nextInt(6));
            }
            if (r.nextInt(6) == 0) { g.setColor(new Color(80, 130, 80, 120)); g.fillOval(x + r.nextInt(36), y + r.nextInt(36), 7, 5); }
        }
    }

    void drawFlowers(Graphics2D g, int tx, int ty, Random r) {
        Color[] pal = {new Color(250, 250, 250), new Color(244, 140, 176), new Color(252, 222, 90), new Color(184, 150, 236)};
        for (int i = 0; i < 4; i++) {
            int fx = tx * TILE + 8 + r.nextInt(TILE - 16), fy = ty * TILE + 12 + r.nextInt(TILE - 18);
            g.setColor(new Color(60, 110, 50)); g.drawLine(fx, fy, fx, fy + 6);
            g.setColor(pal[r.nextInt(pal.length)]);
            g.fillOval(fx - 4, fy - 2, 4, 4); g.fillOval(fx, fy - 2, 4, 4); g.fillOval(fx - 2, fy - 4, 4, 4); g.fillOval(fx - 2, fy, 4, 4);
            g.setColor(new Color(250, 200, 60)); g.fillOval(fx - 1, fy - 1, 3, 3);
        }
    }

    void drawPathPatch(Graphics2D g, int tx, int ty, Random r) {
        int x = tx * TILE, y = ty * TILE;
        g.setColor(new Color(160, 130, 90, 190)); g.fillOval(x + 2, y + 8, TILE - 4, TILE - 16);
        g.setColor(new Color(130, 104, 70, 190));
        for (int i = 0; i < 6; i++) g.fillOval(x + 8 + r.nextInt(28), y + 14 + r.nextInt(20), 3, 2);
    }

    void drawWaterBase(Graphics2D g, Area a, int tx, int ty) {
        int x = tx * TILE, y = ty * TILE;
        g.setColor(new Color(196, 180, 130)); g.fillRect(x, y, TILE, TILE);
        int l = tileAt(a, tx - 1, ty) == 'W' ? 0 : 5, rr = tileAt(a, tx + 1, ty) == 'W' ? 0 : 5;
        int t = tileAt(a, tx, ty - 1) == 'W' ? 0 : 5, b = tileAt(a, tx, ty + 1) == 'W' ? 0 : 5;
        g.setPaint(new GradientPaint(x, y, new Color(80, 146, 204), x, y + TILE, new Color(44, 100, 160)));
        g.fillRect(x + l, y + t, TILE - l - rr, TILE - t - b);
        g.setColor(new Color(255, 255, 255, 40));
        if (t > 0) g.drawLine(x + l, y + t, x + TILE - rr, y + t);
    }

    void drawTree(Graphics2D g, int ai, int tx, int ty, Random r) {
        int cxp = tx * TILE + TILE / 2 + r.nextInt(5) - 2, base = ty * TILE + TILE - 5;
        g.setColor(new Color(0, 0, 0, 80)); g.fillOval(cxp - 20, base - 7, 40, 14);
        g.setColor(new Color(92, 64, 40)); g.fillRoundRect(cxp - 5, base - 20, 10, 20, 4, 4);
        g.setColor(new Color(70, 48, 30)); g.fillRect(cxp + 1, base - 20, 4, 20);
        Color d = ai == 0 ? new Color(52, 118, 56) : new Color(26, 66, 42);
        Color m = ai == 0 ? new Color(76, 156, 70) : new Color(38, 92, 56);
        Color l = ai == 0 ? new Color(112, 192, 92) : new Color(58, 122, 74);
        g.setColor(d); g.fillOval(cxp - 23, base - 56, 46, 42);
        g.setColor(m); g.fillOval(cxp - 18, base - 62, 36, 38);
        g.setColor(l); g.fillOval(cxp - 12, base - 64, 22, 20);
        g.setColor(new Color(255, 255, 255, 40)); g.fillOval(cxp - 9, base - 61, 10, 7);
        g.setColor(d);
        for (int i = 0; i < 3; i++) g.fillOval(cxp - 20 + r.nextInt(30), base - 40 + r.nextInt(18), 8, 6);
    }

    void drawStone(Graphics2D g, int tx, int ty, Random r) {
        int x = tx * TILE, y = ty * TILE;
        g.setColor(new Color(0, 0, 0, 90)); g.fillRect(x + 3, y + TILE - 4, TILE, 7);
        g.setColor(new Color(62, 64, 82)); g.fillRoundRect(x, y + 6, TILE, TILE - 6, 6, 6);
        g.setPaint(new GradientPaint(x, y, new Color(156, 158, 178), x, y + TILE - 10, new Color(114, 116, 138)));
        g.fillRoundRect(x + 1, y + 1, TILE - 2, TILE - 12, 8, 8);
        g.setColor(new Color(52, 54, 72, 170));
        g.drawLine(x + 4, y + TILE / 2 - 5, x + TILE - 4, y + TILE / 2 - 5);
        int sx = x + 10 + r.nextInt(TILE - 20);
        g.drawLine(sx, y + 4, sx, y + TILE / 2 - 5);
        int sx2 = x + TILE - (sx - x);
        g.drawLine(sx2, y + TILE / 2 - 5, sx2, y + TILE - 12);
        g.setColor(new Color(255, 255, 255, 50)); g.drawLine(x + 4, y + 3, x + TILE - 5, y + 3);
        if (r.nextInt(3) == 0) { g.setColor(new Color(88, 140, 78, 160)); g.fillOval(x + r.nextInt(30), y + r.nextInt(14), 12, 6); }
    }

    // ================================================================== rendering: helpers
    BufferedImage glowSprite(Color c) {
        int key = c.getRGB() & 0xFFFFFF;
        BufferedImage s = glowCache.get(key);
        if (s == null) {
            s = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = s.createGraphics();
            g.setPaint(new RadialGradientPaint(new Point2D.Float(32, 32), 32, new float[]{0f, 0.35f, 1f},
                new Color[]{new Color(c.getRed(), c.getGreen(), c.getBlue(), 255), new Color(c.getRed(), c.getGreen(), c.getBlue(), 110), new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)}));
            g.fillRect(0, 0, 64, 64);
            g.dispose();
            glowCache.put(key, s);
        }
        return s;
    }

    void glow(Graphics2D g, double x, double y, double r, Color c, double alpha) {
        if (alpha <= 0.01 || r < 1) return;
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha)));
        g.drawImage(glowSprite(c), (int) (x - r), (int) (y - r), (int) (r * 2), (int) (r * 2), null);
        g.setComposite(old);
    }

    static void text(Graphics2D g, String s, double x, double y, Color c) {
        g.setColor(new Color(0, 0, 0, 150)); g.drawString(s, (float) x + 1, (float) y + 2);
        g.setColor(c); g.drawString(s, (float) x, (float) y);
    }
    static void textC(Graphics2D g, String s, double cx, double y, Color c) { text(g, s, cx - g.getFontMetrics().stringWidth(s) / 2.0, y, c); }
    static void textR(Graphics2D g, String s, double rx, double y, Color c) { text(g, s, rx - g.getFontMetrics().stringWidth(s), y, c); }
    static void spaced(Graphics2D g, String s, double cx, double y, double sp, Paint p, Color shadow) {
        FontMetrics fm = g.getFontMetrics();
        double total = sp * (s.length() - 1);
        for (char ch : s.toCharArray()) total += fm.charWidth(ch);
        double x = cx - total / 2;
        for (char ch : s.toCharArray()) {
            String t = String.valueOf(ch);
            if (shadow != null) { g.setColor(shadow); g.drawString(t, (float) x + 2, (float) y + 4); }
            g.setPaint(p); g.drawString(t, (float) x, (float) y);
            x += fm.charWidth(ch) + sp;
        }
    }

    static void panel(Graphics2D g, int x, int y, int w, int h) {
        g.setColor(new Color(8, 12, 24, 205)); g.fillRoundRect(x, y, w, h, 16, 16);
        g.setPaint(new GradientPaint(x, y, new Color(255, 255, 255, 30), x, y + h, new Color(255, 255, 255, 0)));
        g.fillRoundRect(x, y, w, h, 16, 16);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(new Color(255, 255, 255, 52)); g.drawRoundRect(x, y, w, h, 16, 16);
    }

    static Path2D heart(double cx, double cy, double size) {
        double s = size / 2;
        Path2D.Double p = new Path2D.Double();
        p.moveTo(cx, cy + s * 0.95);
        p.curveTo(cx - s * 1.7, cy - s * 0.1, cx - s * 0.85, cy - s * 1.25, cx, cy - s * 0.4);
        p.curveTo(cx + s * 0.85, cy - s * 1.25, cx + s * 1.7, cy - s * 0.1, cx, cy + s * 0.95);
        p.closePath();
        return p;
    }

    static Path2D diamond(double cx, double cy, double w, double h) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(cx, cy - h); p.lineTo(cx + w, cy); p.lineTo(cx, cy + h); p.lineTo(cx - w, cy); p.closePath();
        return p;
    }

    static List<String> wrap(String s, FontMetrics fm, int maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String t = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(t) > maxW && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); }
            else line = new StringBuilder(t);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    void keycap(Graphics2D g, String label, int x, int y, int w) {
        g.setColor(new Color(255, 255, 255, 34)); g.fillRoundRect(x, y, w, 22, 7, 7);
        g.setColor(new Color(255, 255, 255, 90)); g.setStroke(new BasicStroke(1.2f)); g.drawRoundRect(x, y, w, 22, 7, 7);
        g.setColor(new Color(0, 0, 0, 50)); g.drawLine(x + 3, y + 23, x + w - 3, y + 23);
        g.setFont(F_TINY); g.setColor(CREAM);
        g.drawString(label, x + (w - g.getFontMetrics().stringWidth(label)) / 2, y + 15);
    }

    void drawControls(Graphics2D g, int y, float alpha) {
        String[][] items = {{"W A S D", "Move"}, {"SPACE", "Cast"}, {"E", "Talk"}, {"P", "Pause"}, {"M", "Sound"}};
        int total = 0;
        int[] cw = new int[items.length], lw = new int[items.length];
        for (int i = 0; i < items.length; i++) {
            g.setFont(F_TINY); cw[i] = g.getFontMetrics().stringWidth(items[i][0]) + 18;
            g.setFont(F_SM); lw[i] = g.getFontMetrics().stringWidth(items[i][1]);
            total += cw[i] + 8 + lw[i] + (i < items.length - 1 ? 24 : 0);
        }
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, alpha))));
        int x = (W - total) / 2;
        panel(g, x - 18, y - 10, total + 36, 42);
        for (int i = 0; i < items.length; i++) {
            keycap(g, items[i][0], x, y, cw[i]); x += cw[i] + 8;
            g.setFont(F_SM); text(g, items[i][1], x, y + 16, MUTED); x += lw[i] + 24;
        }
        g.setComposite(old);
    }

    // ================================================================== rendering: main
    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        double sc = Math.min(getWidth() / (double) W, getHeight() / (double) H);
        g.setColor(Color.BLACK); g.fillRect(0, 0, getWidth(), getHeight());
        g.translate((getWidth() - W * sc) / 2, (getHeight() - H * sc) / 2);
        g.scale(sc, sc);
        g.clipRect(0, 0, W, H);
        render(g);
        g.dispose();
    }

    void render(Graphics2D g) {
        switch (state) {
            case TITLE: drawTitle(g); break;
            case WIN: drawWin(g); break;
            default:
                drawWorld(g);
                drawHUD(g);
                if (state == State.TALKING) drawDialogue(g);
                if (state == State.PAUSED) drawPause(g);
                if (state == State.LOSE) drawLose(g);
        }
        if (fadeAlpha > 0) {
            g.setColor(new Color(0, 0, 0, (int) (Math.min(1, fadeAlpha) * 255)));
            g.fillRect(0, 0, W, H);
        }
    }

    // ------------------------------------------------------------------ world
    void drawWorld(Graphics2D g0) {
        Area a = AREAS[area];
        Graphics2D g = (Graphics2D) g0.create();
        if (shake > 0.4) g.translate((rand.nextDouble() - 0.5) * shake * 2, (rand.nextDouble() - 0.5) * shake * 2);
        g.drawImage(layers[area], 0, 0, null);
        drawWaterShimmer(g, a);
        drawPortal(g, a);

        drawList.clear();
        for (Echo e : echoes) drawList.add(new DI(e.y, gg -> drawEcho(gg, e)));
        for (Slime s : slimes) if (s.alive) drawList.add(new DI(s.y, gg -> drawSlime(gg, s)));
        if (boss != null && boss.alive) drawList.add(new DI(boss.y, gg -> drawBoss(gg, boss)));
        if (npc != null) drawList.add(new DI(npc.y, gg -> drawNpc(gg, npc)));
        if (dying == 0 && hearts > 0 && (invuln <= 0 || (invuln / 5) % 2 == 0))
            drawList.add(new DI(py, gg -> drawMage(gg, px, py, facing, walkAnim, moving, 1.0, castAnim)));
        drawList.sort(Comparator.comparingDouble(d -> d.y));
        for (DI d : drawList) d.fn.accept(g);

        if (state == State.PLAYING && nearNpc()) drawTalkPrompt(g);
        for (Bolt b : bolts) drawBolt(g, b);
        drawParticles(g);
        for (Popup p : popups) {
            g.setFont(F_UI);
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, p.life / 25f)));
            textC(g, p.text, p.x, p.y, p.c);
            g.setComposite(old);
        }
        drawAmbient(g, a);
        drawLighting(g, a);
        if (portalOpen && state != State.TALKING) drawCompass(g, a);
        g.dispose();

        if (hurtFlash > 0) {
            g0.setPaint(new RadialGradientPaint(new Point2D.Float(W / 2f, H / 2f), 470, new float[]{0.35f, 1f},
                new Color[]{new Color(220, 30, 50, 0), new Color(220, 30, 50, (int) (170 * hurtFlash))}));
            g0.fillRect(0, 0, W, H);
        }
    }

    void drawWaterShimmer(Graphics2D g, Area a) {
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int ty = 0; ty < ROWS; ty++) for (int tx = 0; tx < COLS; tx++) {
            if (tileAt(a, tx, ty) != 'W') continue;
            for (int k = 0; k < 3; k++) {
                double ph = tick * 0.03 + tx * 1.7 + ty * 2.3 + k * 2.1;
                int al = (int) ((0.15 + 0.15 * Math.sin(ph * 1.3)) * 255);
                g.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, al))));
                int lx = tx * TILE + 8 + (int) (8 * Math.sin(ph)), ly = ty * TILE + 10 + k * 13;
                g.drawLine(lx, ly, lx + 14, ly);
            }
        }
    }

    void drawPortal(Graphics2D g, Area a) {
        double x = cx(a.portalX), y = cx(a.portalY);
        g.setColor(new Color(0, 0, 0, 70)); g.fillOval((int) x - 28, (int) y - 22, 56, 52);
        g.setColor(new Color(26, 30, 48)); g.fillOval((int) x - 26, (int) y - 26, 52, 52);
        g.setStroke(new BasicStroke(4f));
        g.setColor(portalOpen ? new Color(150, 220, 255) : new Color(96, 106, 140));
        g.drawOval((int) x - 26, (int) y - 26, 52, 52);
        for (int i = 0; i < 8; i++) {                       // rune marks
            double ang = i * Math.PI / 4 + (portalOpen ? tick * 0.02 : 0);
            double rx = x + Math.cos(ang) * 20, ry = y + Math.sin(ang) * 20;
            g.setColor(portalOpen ? new Color(150, 230, 255, 220) : new Color(110, 190, 220, 70));
            g.fill(diamond(rx, ry, 2.5, 4));
        }
        if (portalOpen) {
            double pulse = 1 + Math.sin(tick * 0.1) * 0.08;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) (22 * pulse), new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(255, 255, 255, 255), new Color(110, 200, 255, 230), new Color(60, 110, 220, 120)}));
            g.fillOval((int) (x - 22 * pulse), (int) (y - 22 * pulse), (int) (44 * pulse), (int) (44 * pulse));
            g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 3; i++) {
                g.setColor(new Color(255, 255, 255, 190 - i * 40));
                int r = 8 + i * 6;
                g.drawArc((int) x - r, (int) y - r, r * 2, r * 2, (int) (tick * (3 + i) * (i % 2 == 0 ? 1 : -1)) + i * 90, 130);
            }
            if (tick % 4 == 0 && state == State.PLAYING)
                spawn(x + (rand.nextDouble() - 0.5) * 36, y + 10, 0, -0.9, 0, 40, 2.5, CYAN);
        }
    }

    void drawEcho(Graphics2D g, Echo e) {
        double bob = Math.sin(tick * 0.08 + e.phase) * 4;
        double x = e.x, y = e.y - 10 + bob;
        g.setColor(new Color(0, 0, 0, 60)); g.fillOval((int) x - 9, (int) e.y + 8, 18, 6);
        double w = 4 + 8 * Math.abs(Math.cos(tick * 0.05 + e.phase));
        Path2D d = diamond(x, y, w, 14);
        g.setPaint(new GradientPaint((float) x, (float) y - 14, new Color(255, 248, 200), (float) x, (float) y + 14, new Color(240, 176, 56)));
        g.fill(d);
        g.setColor(new Color(255, 255, 255, 190)); g.setStroke(new BasicStroke(1.3f)); g.draw(d);
        g.setColor(new Color(255, 255, 255, 220)); g.fillOval((int) (x - 2), (int) (y - 8), 3, 4);
        if (tick % 18 == 0 && state == State.PLAYING) spawn(x + (rand.nextDouble() - 0.5) * 16, y + 6, 0, -0.4, 0, 28, 2, GOLD);
    }

    void drawSlime(Graphics2D g, Slime s) {
        double hop = Math.max(0, Math.sin(s.hop));
        double w = 15 * (1 - 0.14 * hop + 0.12 * (1 - hop)), h = 13 * (1 + 0.28 * hop - 0.1 * (1 - hop));
        double base = s.y + 13 - hop * 9;
        g.setColor(new Color(0, 0, 0, (int) (80 * (1 - hop * 0.45)))); g.fillOval((int) (s.x - w * 0.9), (int) (s.y + 8), (int) (w * 1.8), 9);
        Ellipse2D.Double body = new Ellipse2D.Double(s.x - w, base - h * 2, w * 2, h * 2);
        g.setPaint(new GradientPaint((float) s.x, (float) (base - h * 2), new Color(150, 240, 120), (float) s.x, (float) base, new Color(46, 148, 70)));
        g.fill(body);
        g.setColor(new Color(24, 96, 50)); g.setStroke(new BasicStroke(1.6f)); g.draw(body);
        g.setColor(new Color(255, 255, 255, 120)); g.fillOval((int) (s.x - w * 0.6), (int) (base - h * 1.75), (int) (w * 0.6), (int) (h * 0.5));
        double ey = base - h * 1.1;
        for (int i = -1; i <= 1; i += 2) {
            double ex = s.x + i * 5.5;
            g.setColor(Color.WHITE); g.fillOval((int) (ex - 3.6), (int) (ey - 3.6), 7, 8);
            g.setColor(new Color(20, 40, 30)); g.fillOval((int) (ex - 1.6 + s.eyeX * 1.6), (int) (ey - 1.6 + s.eyeY * 1.6), 4, 4);
            if (s.chasing) { g.setColor(new Color(24, 96, 50)); g.setStroke(new BasicStroke(1.8f)); g.drawLine((int) (ex - i * 4), (int) (ey - 6 + 0), (int) (ex + i * 3), (int) (ey - 4)); }
        }
    }

    void drawBoss(Graphics2D g, Boss b) {
        boolean rage = b.health <= b.max / 2;
        double pulse = Math.sin(tick * 0.1) * 2;
        double r = 28 + pulse;
        g.setColor(new Color(0, 0, 0, 80)); g.fillOval((int) b.x - 30, (int) b.y + 20, 60, 16);
        for (int i = 0; i < 5; i++) {                      // orbiting shards
            double ang = tick * (rage ? 0.045 : 0.03) + i * Math.PI * 2 / 5;
            double sx = b.x + Math.cos(ang) * 46, sy = b.y + Math.sin(ang) * 18 - 4;
            g.setColor(rage ? new Color(255, 110, 130) : new Color(190, 140, 255));
            g.fill(diamond(sx, sy, 4, 8));
        }
        Color c1 = rage ? new Color(190, 50, 90) : new Color(140, 70, 190), c2 = rage ? new Color(80, 14, 40) : new Color(56, 22, 92);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(b.x - 6, b.y - 10), (float) r * 1.4f, new float[]{0f, 1f}, new Color[]{c1, c2}));
        g.fill(new Ellipse2D.Double(b.x - r, b.y - r, r * 2, r * 2));
        g.setColor(rage ? new Color(255, 160, 180) : new Color(220, 180, 255)); g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(b.x - r, b.y - r, r * 2, r * 2));
        Path2D crown = new Path2D.Double();                // crown spikes
        crown.moveTo(b.x - 18, b.y - r + 6); crown.lineTo(b.x - 12, b.y - r - 12); crown.lineTo(b.x - 5, b.y - r + 2);
        crown.lineTo(b.x, b.y - r - 17); crown.lineTo(b.x + 5, b.y - r + 2); crown.lineTo(b.x + 12, b.y - r - 12); crown.lineTo(b.x + 18, b.y - r + 6);
        crown.closePath();
        g.setColor(GOLD); g.fill(crown);
        Color eye = rage ? new Color(255, 80, 80) : new Color(255, 226, 100);
        for (int i = -1; i <= 1; i += 2) {
            Path2D e = new Path2D.Double();
            e.moveTo(b.x + i * 4, b.y - 4); e.lineTo(b.x + i * 15, b.y - 10 + 0); e.lineTo(b.x + i * 13, b.y + 2); e.closePath();
            g.setColor(eye); g.fill(e);
        }
        g.setColor(new Color(20, 8, 30)); g.setStroke(new BasicStroke(2f));
        g.drawLine((int) b.x - 10, (int) b.y + 12, (int) b.x - 5, (int) b.y + 16);
        g.drawLine((int) b.x - 5, (int) b.y + 16, (int) b.x, (int) b.y + 12);
        g.drawLine((int) b.x, (int) b.y + 12, (int) b.x + 5, (int) b.y + 16);
        g.drawLine((int) b.x + 5, (int) b.y + 16, (int) b.x + 10, (int) b.y + 12);
        if (b.flash > 0) { g.setColor(new Color(255, 255, 255, 40 + b.flash * 25)); g.fill(new Ellipse2D.Double(b.x - r, b.y - r, r * 2, r * 2)); }
    }

    void drawNpc(Graphics2D g, NPC n) {
        double bob = Math.sin(tick * 0.05) * 3;
        g.setColor(new Color(0, 0, 0, 70)); g.fillOval((int) n.x - 14, (int) n.y + 15, 28, 9);
        double y = n.y + bob;
        Path2D robe = new Path2D.Double();
        robe.moveTo(n.x - 9, y - 6); robe.lineTo(n.x + 9, y - 6); robe.lineTo(n.x + 16, y + 20); robe.lineTo(n.x - 16, y + 20); robe.closePath();
        g.setPaint(new GradientPaint((float) n.x, (float) y - 6, shade(n.color, 40), (float) n.x, (float) y + 20, shade(n.color, -60)));
        g.fill(robe);
        g.setColor(new Color(255, 255, 255, 80)); g.setStroke(new BasicStroke(1.4f)); g.draw(robe);
        g.setColor(shade(n.color, -50)); g.fillOval((int) n.x - 11, (int) y - 22, 22, 22);
        g.setColor(new Color(10, 12, 20)); g.fillOval((int) n.x - 7, (int) y - 17, 14, 13);
        g.setColor(Color.WHITE); g.fillOval((int) n.x - 5, (int) y - 13, 3, 4); g.fillOval((int) n.x + 2, (int) y - 13, 3, 4);
        for (int i = 0; i < 3; i++) {
            double ang = tick * 0.04 + i * 2.1;
            g.setColor(new Color(255, 255, 255, 190)); g.fillOval((int) (n.x + Math.cos(ang) * 22), (int) (y - 4 + Math.sin(ang) * 8), 3, 3);
        }
    }

    void drawTalkPrompt(Graphics2D g) {
        double by = npc.y - 48 + Math.sin(tick * 0.12) * 2;
        g.setColor(new Color(10, 14, 26, 220)); g.fillRoundRect((int) npc.x - 14, (int) by - 12, 28, 24, 10, 10);
        g.setColor(new Color(255, 255, 255, 120)); g.setStroke(new BasicStroke(1.2f)); g.drawRoundRect((int) npc.x - 14, (int) by - 12, 28, 24, 10, 10);
        g.fillPolygon(new int[]{(int) npc.x - 4, (int) npc.x + 4, (int) npc.x}, new int[]{(int) by + 12, (int) by + 12, (int) by + 18}, 3);
        g.setFont(F_UI); textC(g, "E", npc.x, by + 5, CREAM);
    }

    void drawMage(Graphics2D g0, double x, double y, int face, double anim, boolean mv, double scale, double orb) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x, y); g.scale(scale, scale);
        double bob = mv ? -Math.abs(Math.sin(anim)) * 3 : Math.sin(tick * 0.07) * -1.2;
        double sway = mv ? Math.sin(anim) * 2.2 : 0;
        boolean up = face == 2, down = face == 3, left = face == 1;
        g.setColor(new Color(0, 0, 0, 75)); g.fillOval(-14, 14, 28, 9);
        g.translate(0, bob);
        double sx = left ? -16 : 16;
        if (up) drawStaff(g, sx, orb);
        Path2D robe = new Path2D.Double();
        robe.moveTo(-10, -2); robe.lineTo(10, -2); robe.lineTo(14 + sway, 19); robe.lineTo(-14 + sway, 19); robe.closePath();
        g.setPaint(new GradientPaint(0, -2, new Color(104, 80, 176), 0, 19, new Color(52, 38, 108)));
        g.fill(robe);
        g.setColor(GOLD); g.setStroke(new BasicStroke(1.8f)); g.drawLine((int) (-14 + sway), 19, (int) (14 + sway), 19);
        g.setColor(new Color(0, 0, 0, 40)); g.drawLine(0, 3, (int) (sway * 0.8), 18);
        g.setColor(GOLD); g.fillRect(-10, 3, 20, 3);
        Color skin = new Color(242, 200, 176), hair = new Color(78, 46, 62);
        if (up) {
            g.setColor(hair); g.fillOval(-9, -19, 18, 18);
        } else {
            g.setColor(hair);
            if (down) { g.fillOval(-10, -18, 6, 16); g.fillOval(4, -18, 6, 16); }
            else g.fillOval(left ? 1 : -10, -17, 9, 15);
            g.setColor(skin); g.fillOval(-8, -19, 16, 17);
            g.setColor(hair); g.fillArc(-9, -21, 18, 16, 0, 180);
            g.setColor(new Color(40, 30, 60));
            if (down) { g.fillOval(-5, -10, 3, 4); g.fillOval(2, -10, 3, 4); }
            else { int ex = left ? -5 : 2; g.fillOval(ex, -10, 3, 4); }
            g.setColor(new Color(255, 150, 160, 110));
            if (down) { g.fillOval(-8, -6, 4, 2); g.fillOval(4, -6, 4, 2); } else g.fillOval(left ? -7 : 3, -6, 4, 2);
        }
        double tip = (left ? 6 : face == 0 ? -6 : 0) - sway;
        g.setColor(new Color(40, 34, 82)); g.fillOval(-15, -23, 30, 9);
        Path2D hat = new Path2D.Double();
        hat.moveTo(-10, -19); hat.lineTo(10, -19); hat.quadTo(4 + tip * 0.3, -30, tip, -43); hat.quadTo(-4 + tip * 0.3, -30, -10, -19); hat.closePath();
        g.setPaint(new GradientPaint(0, -43, new Color(92, 74, 170), 0, -19, new Color(46, 38, 98))); g.fill(hat);
        g.setColor(GOLD); g.fillRect(-10, -22, 20, 3);
        g.fill(diamond(tip * 0.35, -30, 2.4, 3.4));
        if (!up) drawStaff(g, sx, orb);
        g.dispose();
    }

    void drawStaff(Graphics2D g, double sx, double boost) {
        g.setColor(new Color(134, 96, 62)); g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine((int) sx, 16, (int) sx, -26);
        g.setColor(new Color(242, 200, 176)); g.fillOval((int) sx - 3, -3, 6, 6);
        double r = 5 + boost * 3;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(sx, -30), (float) r + 1, new float[]{0f, 1f},
            new Color[]{Color.WHITE, spellUnlocked ? new Color(60, 200, 240) : new Color(160, 100, 255)}));
        g.fill(new Ellipse2D.Double(sx - r, -30 - r, r * 2, r * 2));
    }

    void drawBolt(Graphics2D g, Bolt b) {
        Color c = b.powerful ? CYAN : VIOLET;
        double s = b.powerful ? 12 : 8;
        g.setColor(c); g.fill(new Ellipse2D.Double(b.x - s / 2, b.y - s / 2, s, s));
        g.setColor(Color.WHITE); g.fill(new Ellipse2D.Double(b.x - s / 4, b.y - s / 4, s / 2, s / 2));
    }

    void drawParticles(Graphics2D g) {
        Composite old = g.getComposite();
        for (Particle p : particles) {
            float al = (float) Math.max(0, Math.min(1, p.life / (double) p.max));
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, al));
            g.setColor(p.c);
            double s = p.size * (0.4 + 0.6 * al);
            g.fill(new Ellipse2D.Double(p.x - s / 2, p.y - s / 2, s, s));
        }
        g.setComposite(old);
    }

    void drawAmbient(Graphics2D g, Area a) {
        Color c = area == 0 ? new Color(255, 240, 150) : area == 1 ? new Color(150, 255, 200) : new Color(190, 150, 255);
        for (Mote m : motes) {
            double al = 0.25 + 0.35 * Math.sin(tick * 0.05 + m.phase);
            glow(g, m.x, m.y, m.size, c, al);
            g.setColor(new Color(255, 255, 255, (int) (Math.max(0, al) * 255)));
            g.fillOval((int) m.x - 1, (int) m.y - 1, 3, 3);
        }
    }

    void drawLighting(Graphics2D g, Area a) {
        float rad = (float) (a.lightRadius * (1 + 0.012 * Math.sin(tick * 0.09)));
        Color d = a.dark;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(px, py - 10), rad, new float[]{0f, 0.45f, 1f},
            new Color[]{new Color(d.getRed(), d.getGreen(), d.getBlue(), 0), new Color(d.getRed(), d.getGreen(), d.getBlue(), a.darkEdge / 3),
                new Color(d.getRed(), d.getGreen(), d.getBlue(), a.darkEdge)}));
        g.fillRect(0, 0, W, H);
        g.setColor(a.tint); g.fillRect(0, 0, W, H);
        // light sources punch through the dark
        for (Echo e : echoes) glow(g, e.x, e.y - 8, 50 + 6 * Math.sin(tick * 0.1 + e.phase), GOLD, 0.6);
        for (Bolt b : bolts) glow(g, b.x, b.y, b.powerful ? 46 : 32, b.powerful ? CYAN : VIOLET, 0.8);
        glow(g, px + (facing == 1 ? -16 : 16), py - 29, 40 + castAnim * 26, spellUnlocked ? CYAN : VIOLET, 0.55);
        glow(g, px, py, 70, new Color(255, 236, 200), 0.16);
        if (portalOpen) glow(g, cx(a.portalX), cx(a.portalY), 100 + 8 * Math.sin(tick * 0.1), CYAN, 0.75);
        if (boss != null && boss.alive) glow(g, boss.x, boss.y, 100, boss.health <= boss.max / 2 ? new Color(255, 70, 100) : VIOLET, 0.5);
        for (Slime s : slimes) if (s.alive) glow(g, s.x, s.y, 30, new Color(110, 255, 140), 0.22);
        if (npc != null) glow(g, npc.x, npc.y - 6, 64, npc.color, 0.35);
    }

    void drawCompass(Graphics2D g, Area a) {
        double tx = cx(a.portalX), ty = cx(a.portalY);
        double dist = Math.hypot(tx - px, ty - py);
        if (dist < 110 || dying > 0) return;
        double ang = Math.atan2(ty - py, tx - px);
        double rr = 50 + Math.sin(tick * 0.12) * 3;
        double ax = px + Math.cos(ang) * rr, ay = py + Math.sin(ang) * rr;
        Path2D t = new Path2D.Double();
        t.moveTo(ax + Math.cos(ang) * 9, ay + Math.sin(ang) * 9);
        t.lineTo(ax + Math.cos(ang + 2.5) * 8, ay + Math.sin(ang + 2.5) * 8);
        t.lineTo(ax + Math.cos(ang - 2.5) * 8, ay + Math.sin(ang - 2.5) * 8);
        t.closePath();
        g.setColor(new Color(130, 230, 255, 220)); g.fill(t);
    }

    // ------------------------------------------------------------------ HUD
    void drawHUD(Graphics2D g) {
        Area a = AREAS[area];
        // left: hearts + echo gems
        panel(g, 14, 14, 164, 70);
        for (int i = 0; i < MAX_HEARTS; i++) {
            double hx = 40 + i * 44, hy = 38;
            boolean full = i < hearts;
            double sc = full && hearts == 1 ? 1 + 0.08 * Math.sin(tick * 0.25) : 1;
            Path2D h = heart(hx, hy, 28 * sc);
            if (full) {
                g.setPaint(new GradientPaint((float) hx, (float) hy - 14, new Color(255, 130, 140), (float) hx, (float) hy + 14, new Color(200, 36, 70)));
                g.fill(h);
                g.setColor(new Color(255, 255, 255, 140)); g.fillOval((int) hx - 9, (int) hy - 10, 6, 4);
                g.setColor(new Color(120, 10, 40)); g.setStroke(new BasicStroke(1.6f)); g.draw(h);
            } else {
                g.setColor(new Color(36, 40, 58)); g.fill(h);
                g.setColor(new Color(96, 102, 130)); g.setStroke(new BasicStroke(1.6f)); g.draw(h);
            }
        }
        for (int i = 0; i < a.need; i++) {
            double gx = 28 + i * 22, gy = 68;
            Path2D d = diamond(gx, gy, 6, 8);
            if (i < echoesCollected) {
                g.setPaint(new GradientPaint((float) gx, (float) gy - 8, new Color(255, 246, 190), (float) gx, (float) gy + 8, new Color(240, 176, 56)));
                g.fill(d);
            } else { g.setColor(new Color(40, 44, 62)); g.fill(d); }
            g.setColor(i < echoesCollected ? new Color(255, 255, 255, 190) : new Color(110, 116, 144)); g.setStroke(new BasicStroke(1.2f)); g.draw(d);
        }

        // centre: area + objective
        int pw = 320, px0 = (W - pw) / 2;
        panel(g, px0, 14, pw, 52);
        g.setFont(F_H2); textC(g, a.name, W / 2.0, 36, GOLD);
        String obj; Color oc = CREAM;
        if (portalOpen) { obj = "Enter the glowing portal"; oc = CYAN; }
        else if (echoesCollected < a.need) obj = "Collect Echoes  " + echoesCollected + " / " + a.need;
        else obj = "Defeat the Echo Guardian";
        g.setFont(F_SM); textC(g, obj, W / 2.0, 56, oc);

        // right: score + spell
        int rw = 196, rx = W - 14 - rw;
        panel(g, rx, 14, rw, 70);
        g.setFont(F_TINY); text(g, "SCORE", rx + 14, 32, MUTED); textR(g, "SPELL", rx + rw - 14, 32, MUTED);
        g.setFont(F_NUM); text(g, String.format("%05d", score), rx + 12, 58, CREAM);
        g.setFont(F_TINY); textR(g, spellUnlocked ? "ARCANE BURST" : "BASIC BOLT", rx + rw - 14, 52, spellUnlocked ? CYAN : VIOLET);
        double cd = castMax == 0 ? 1 : 1 - attackCooldown / (double) castMax;
        g.setColor(new Color(255, 255, 255, 30)); g.fillRoundRect(rx + 14, 72, rw - 28, 5, 5, 5);
        g.setColor(spellUnlocked ? CYAN : VIOLET); g.fillRoundRect(rx + 14, 72, (int) ((rw - 28) * cd), 5, 5, 5);

        // boss bar
        if (boss != null && boss.alive) {
            int bw = 420, bx = (W - bw) / 2, by = H - 60;
            panel(g, bx - 16, by - 26, bw + 32, 50);
            g.setFont(F_TINY); textC(g, "ECHO GUARDIAN", W / 2.0, by - 8, new Color(255, 190, 220));
            g.setColor(new Color(0, 0, 0, 160)); g.fillRoundRect(bx, by, bw, 14, 8, 8);
            g.setPaint(new GradientPaint(bx, by, new Color(255, 100, 130), bx + bw, by, new Color(190, 60, 220)));
            g.fillRoundRect(bx, by, (int) (bw * Math.max(0, bossBar)), 14, 8, 8);
            g.setColor(new Color(255, 255, 255, 60)); g.drawRoundRect(bx, by, bw, 14, 8, 8);
            g.setColor(new Color(0, 0, 0, 90));
            for (int i = 1; i < boss.max; i++) g.drawLine(bx + bw * i / boss.max, by + 1, bx + bw * i / boss.max, by + 13);
        }

        // hints / banner / toast
        if (hintTicks > 0 && state != State.TALKING) drawControls(g, H - 40, Math.min(1f, hintTicks / 60f));
        if (bannerTimer > 0 && state == State.PLAYING) drawBanner(g, a);
        if (toastTimer > 0) {
            g.setFont(F_UI);
            int tw = g.getFontMetrics().stringWidth(toastText) + 40;
            float al = Math.min(1f, Math.min(toastTimer / 25f, (200 - toastTimer) / 15f));
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, al)));
            panel(g, (W - tw) / 2, 100, tw, 34);
            textC(g, toastText, W / 2.0, 122, CYAN);
            g.setComposite(old);
        }
    }

    void drawBanner(Graphics2D g, Area a) {
        double t = 150 - bannerTimer;
        float al = (float) Math.max(0, Math.min(1, Math.min(t / 25.0, bannerTimer / 40.0)));
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, al));
        g.setPaint(new GradientPaint(0, H / 2f - 80, new Color(0, 0, 0, 0), 0, H / 2f, new Color(0, 0, 0, 170)));
        g.fillRect(0, H / 2 - 80, W, 80);
        g.setPaint(new GradientPaint(0, H / 2f, new Color(0, 0, 0, 170), 0, H / 2f + 80, new Color(0, 0, 0, 0)));
        g.fillRect(0, H / 2, W, 80);
        g.setFont(F_TINY); spaced(g, "AREA " + (area + 1) + " OF 3", W / 2.0, H / 2 - 30, 4, CYAN, null);
        g.setFont(F_H1); spaced(g, a.name.toUpperCase(), W / 2.0, H / 2 + 12, 3, GOLD, new Color(0, 0, 0, 160));
        g.setFont(new Font(Font.SERIF, Font.ITALIC, 16)); textC(g, a.subtitle, W / 2.0, H / 2 + 38, CREAM);
        g.setComposite(old);
    }

    void drawDialogue(Graphics2D g) {
        int bx = 40, bh = 142, by = H - bh - 24, bw = W - 80;
        panel(g, bx, by, bw, bh);
        // portrait
        int pcx = bx + 64, pcy = by + bh / 2 + 4;
        g.setColor(new Color(255, 255, 255, 20)); g.fillOval(pcx - 40, pcy - 40, 80, 80);
        glow(g, pcx, pcy, 54, dlgColor, 0.5);
        Path2D robe = new Path2D.Double();
        robe.moveTo(pcx - 16, pcy - 8); robe.lineTo(pcx + 16, pcy - 8); robe.lineTo(pcx + 30, pcy + 34); robe.lineTo(pcx - 30, pcy + 34); robe.closePath();
        g.setPaint(new GradientPaint(pcx, pcy - 8, shade(dlgColor, 40), pcx, pcy + 34, shade(dlgColor, -60))); g.fill(robe);
        g.setColor(shade(dlgColor, -50)); g.fillOval(pcx - 20, pcy - 40, 40, 40);
        g.setColor(new Color(10, 12, 20)); g.fillOval(pcx - 13, pcy - 32, 26, 24);
        g.setColor(Color.WHITE); g.fillOval(pcx - 8, pcy - 24, 5, 7); g.fillOval(pcx + 3, pcy - 24, 5, 7);
        g.setColor(new Color(255, 255, 255, 90)); g.setStroke(new BasicStroke(1.4f)); g.drawOval(pcx - 40, pcy - 40, 80, 80);
        // name tab
        g.setFont(F_UI);
        int nw = g.getFontMetrics().stringWidth(dlgName) + 36;
        panel(g, bx + 120, by - 16, nw, 30);
        text(g, dlgName, bx + 138, by + 4, GOLD);
        // text
        g.setFont(F_TEXT);
        List<String> lines = wrap(dlgLines[dlgIndex], g.getFontMetrics(), bw - 120 - 40);
        int remaining = (int) dlgTyped, ty = by + 52;
        for (String ln : lines) {
            String show = ln.substring(0, Math.min(ln.length(), Math.max(0, remaining)));
            text(g, show, bx + 120, ty, CREAM);
            remaining -= ln.length() + 1; ty += 26;
        }
        g.setFont(F_TINY);
        text(g, (dlgIndex + 1) + " / " + dlgLines.length, bx + 120, by + bh - 14, MUTED);
        if (dlgTyped >= dlgLines[dlgIndex].length() && (tick / 25) % 2 == 0) {
            boolean last = dlgIndex == dlgLines.length - 1;
            textR(g, (last ? "E  Close" : "E  Next") + "  \u25BC", bx + bw - 20, by + bh - 14, CYAN);
        }
    }

    void drawPause(Graphics2D g) {
        g.setColor(new Color(6, 8, 18, 190)); g.fillRect(0, 0, W, H);
        g.setFont(F_H1); spaced(g, "PAUSED", W / 2.0, 220, 8, CREAM, new Color(0, 0, 0, 160));
        g.setFont(F_UI);
        textC(g, "P / ESC  \u2014  Resume", W / 2.0, 280, CYAN);
        textC(g, "Q  \u2014  Quit to title", W / 2.0, 308, MUTED);
        drawControls(g, 360, 1f);
    }

    void drawLose(Graphics2D g) {
        g.setColor(new Color(24, 4, 10, 200)); g.fillRect(0, 0, W, H);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(W / 2f, H / 2f), 460, new float[]{0.3f, 1f},
            new Color[]{new Color(180, 20, 40, 0), new Color(180, 20, 40, 120)}));
        g.fillRect(0, 0, W, H);
        g.setFont(F_TITLE.deriveFont(58f));
        spaced(g, "GAME OVER", W / 2.0, 200, 6, new GradientPaint(0, 150, new Color(255, 150, 160), 0, 200, new Color(210, 60, 80)), new Color(0, 0, 0, 170));
        g.setFont(new Font(Font.SERIF, Font.ITALIC, 18)); textC(g, "The echoes fade into silence\u2026", W / 2.0, 238, MUTED);
        panel(g, W / 2 - 150, 268, 300, 96);
        g.setFont(F_SM);
        text(g, "Score", W / 2 - 120, 298, MUTED); g.setFont(F_UI); textR(g, String.format("%05d", score), W / 2 + 120, 298, CREAM);
        g.setFont(F_SM);
        text(g, "Reached", W / 2 - 120, 322, MUTED); g.setFont(F_UI); textR(g, AREAS[area].name, W / 2 + 120, 322, CREAM);
        g.setFont(F_SM);
        text(g, "Echoes collected", W / 2 - 120, 346, MUTED); g.setFont(F_UI); textR(g, String.valueOf(totalEchoes), W / 2 + 120, 346, CREAM);
        g.setFont(F_UI);
        float a = 0.8f + 0.2f * (float) Math.sin(tick * 0.08);
        textC(g, "ENTER  \u2014  Retry this area", W / 2.0, 412, new Color(110, 220, 240, (int) (255 * a)));
        textC(g, "ESC  \u2014  Title screen", W / 2.0, 440, MUTED);
    }

    // ------------------------------------------------------------------ title / win screens
    void drawSky(Graphics2D g, Color top, Color bottom, double moonX, double moonY) {
        g.setPaint(new GradientPaint(0, 0, top, 0, H, bottom)); g.fillRect(0, 0, W, H);
        for (int i = 0; i < starX.length; i++) {
            double al = 0.35 + 0.65 * Math.abs(Math.sin(tick * 0.025 + i));
            g.setColor(new Color(255, 255, 255, (int) (al * 200)));
            double s = starS[i]; g.fill(new Ellipse2D.Double(starX[i], starY[i], s, s));
        }
        glow(g, moonX, moonY, 150, new Color(190, 200, 255), 0.5);
        g.setColor(new Color(236, 240, 255)); g.fillOval((int) moonX - 30, (int) moonY - 30, 60, 60);
        g.setColor(new Color(205, 212, 236));
        g.fillOval((int) moonX - 14, (int) moonY - 12, 14, 12); g.fillOval((int) moonX + 6, (int) moonY + 6, 10, 9); g.fillOval((int) moonX + 4, (int) moonY - 18, 8, 7);
        Color[] hc = {new Color(30, 34, 66), new Color(22, 40, 58), new Color(14, 28, 38)};
        double[] base = {400, 440, 480}, amp = {26, 20, 14}, fr = {0.007, 0.011, 0.016};
        for (int l = 0; l < 3; l++) {
            Path2D.Double hill = new Path2D.Double();
            hill.moveTo(0, H);
            for (int x = 0; x <= W; x += 8) hill.lineTo(x, base[l] + amp[l] * Math.sin(x * fr[l] + l * 1.7 + tick * 0.0015 * (l + 1)));
            hill.lineTo(W, H); hill.closePath();
            g.setColor(hc[l]); g.fill(hill);
        }
    }

    void drawTitle(Graphics2D g) {
        drawSky(g, new Color(8, 10, 28), new Color(60, 38, 92), 640, 74);
        for (int i = 0; i < 8; i++) {                         // floating echoes
            double x = 60 + i * 96 + Math.sin(tick * 0.01 + i) * 20;
            double y = ((H + 40) - (tick * (0.25 + (i % 3) * 0.12) + i * 90) % (H + 80));
            glow(g, x, y, 22, GOLD, 0.5);
            g.setColor(new Color(255, 236, 160)); g.fill(diamond(x, y, 3.5 + Math.abs(Math.sin(tick * 0.04 + i)) * 3, 8));
        }
        drawMage(g, 150, 428, 0, 0, false, 1.9, 0.2 + 0.2 * Math.sin(tick * 0.05));
        glow(g, 150 + 30 * 1.9 / 1.0 * 0.5, 428 - 29 * 1.9, 60, VIOLET, 0.5);
        glow(g, W / 2.0, 168, 280, GOLD, 0.16);
        g.setFont(F_TITLE);
        spaced(g, "ECHO PATH", W / 2.0, 192, 6, new GradientPaint(0, 130, new Color(255, 238, 176), 0, 192, new Color(226, 160, 70)), new Color(0, 0, 0, 160));
        g.setFont(F_UI); spaced(g, "A  JAVA  2D  ADVENTURE", W / 2.0, 226, 5, CYAN, null);
        g.setFont(F_TINY); spaced(g, "EXPLORE   \u2022   COLLECT   \u2022   MASTER MAGIC   \u2022   DEFEAT THE BOSS", W / 2.0, 262, 2, MUTED, null);
        double pulse = 0.65 + 0.35 * Math.sin(tick * 0.07);
        int pw = 260, py0 = 296;
        g.setColor(new Color(14, 20, 40, 235)); g.fillRoundRect((W - pw) / 2, py0, pw, 44, 22, 22);
        g.setColor(new Color(110, 220, 240, (int) (30 + 40 * pulse))); g.fillRoundRect((W - pw) / 2, py0, pw, 44, 22, 22);
        g.setColor(new Color(110, 220, 240, (int) (110 + 120 * pulse))); g.setStroke(new BasicStroke(1.6f)); g.drawRoundRect((W - pw) / 2, py0, pw, 44, 22, 22);
        g.setFont(F_UI); spaced(g, "PRESS  ENTER  TO  BEGIN", W / 2.0, py0 + 27, 2, CREAM, null);
        drawControls(g, H - 82, 1f);
        g.setFont(F_TINY);
        textC(g, "Joshua Dubouzet  \u00B7  ICT 11  \u00B7  STI College Cagayan de Oro", W / 2.0, H - 24, new Color(150, 156, 180));
        textR(g, sfx.muted ? "SOUND OFF" : "SOUND ON", W - 16, 20, new Color(150, 156, 180));
    }

    void drawWin(Graphics2D g) {
        drawSky(g, new Color(12, 30, 40), new Color(70, 120, 110), 712, 64);
        glow(g, W / 2.0, 150, 300, GOLD, 0.22);
        drawParticles(g);
        g.setFont(F_TITLE.deriveFont(52f));
        spaced(g, "PATH COMPLETE", W / 2.0, 150, 5, new GradientPaint(0, 100, new Color(255, 240, 180), 0, 150, new Color(230, 170, 70)), new Color(0, 0, 0, 150));
        g.setFont(new Font(Font.SERIF, Font.ITALIC, 18)); textC(g, "The Echoes are whole once more.", W / 2.0, 186, CREAM);
        panel(g, W / 2 - 170, 212, 340, 168);
        int stars = hitsTaken <= 3 ? 3 : hitsTaken <= 8 ? 2 : 1;
        for (int i = 0; i < 3; i++) {
            Path2D s = new Path2D.Double();
            double cx0 = W / 2.0 + (i - 1) * 46, cy0 = 246;
            for (int k = 0; k < 10; k++) {
                double r = k % 2 == 0 ? 15 : 6.5, ang = -Math.PI / 2 + k * Math.PI / 5;
                if (k == 0) s.moveTo(cx0 + Math.cos(ang) * r, cy0 + Math.sin(ang) * r); else s.lineTo(cx0 + Math.cos(ang) * r, cy0 + Math.sin(ang) * r);
            }
            s.closePath();
            g.setColor(i < stars ? GOLD : new Color(50, 56, 76)); g.fill(s);
            g.setColor(i < stars ? new Color(255, 255, 255, 170) : new Color(100, 108, 134)); g.setStroke(new BasicStroke(1.3f)); g.draw(s);
        }
        long sec = playTicks / 60;
        String[][] rows = {{"Score", String.format("%05d", score)}, {"Echoes collected", totalEchoes + " / 11"},
            {"Slimes defeated", String.valueOf(defeated)}, {"Time", String.format("%d:%02d", sec / 60, sec % 60)}};
        for (int i = 0; i < rows.length; i++) {
            int y = 292 + i * 22;
            g.setFont(F_SM); text(g, rows[i][0], W / 2 - 140, y, MUTED);
            g.setFont(F_UI); textR(g, rows[i][1], W / 2 + 140, y, CREAM);
        }
        g.setFont(F_UI);
        float a = 0.8f + 0.2f * (float) Math.sin(tick * 0.08);
        textC(g, "ENTER  \u2014  Play again", W / 2.0, 430, new Color(110, 220, 240, (int) (255 * a)));
        textC(g, "ESC  \u2014  Title screen", W / 2.0, 458, MUTED);
    }

    // ================================================================== sound
    static final class Sfx {
        static final float RATE = 22050f;
        static final AudioFormat FMT = new AudioFormat(RATE, 16, 1, true, false);
        final HashMap<String, byte[]> clips = new HashMap<>();
        final ExecutorService pool = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "sfx"); t.setDaemon(true); return t; });
        volatile boolean muted = false, failed = false;

        Sfx() {
            clips.put("cast", tone(620, 980, 110, 0.22, 0));
            clips.put("burst", tone(480, 1250, 130, 0.26, 0));
            clips.put("echo", seq(new double[]{880, 1175, 1480}, 70, 0.24));
            clips.put("hit", tone(240, 70, 230, 0.34, 1));
            clips.put("slime", tone(320, 90, 170, 0.28, 2));
            clips.put("portal", seq(new double[]{523, 659, 784, 1047}, 110, 0.24));
            clips.put("talk", tone(420, 440, 35, 0.10, 2));
            clips.put("boss", tone(160, 60, 300, 0.36, 1));
            clips.put("win", seq(new double[]{523, 659, 784, 1047, 1319}, 130, 0.26));
            clips.put("lose", tone(330, 100, 800, 0.30, 1));
        }

        static byte[] tone(double f0, double f1, int ms, double vol, int wave) {
            int n = (int) (RATE * ms / 1000.0);
            byte[] out = new byte[n * 2];
            double phase = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) n, f = f0 + (f1 - f0) * t;
                phase += 2 * Math.PI * f / RATE;
                double s = wave == 0 ? Math.sin(phase) : wave == 1 ? Math.signum(Math.sin(phase)) * 0.6 : 2 / Math.PI * Math.asin(Math.sin(phase));
                double env = Math.min(1, i / (RATE * 0.005)) * (1 - t);
                short v = (short) (s * env * vol * 32767);
                out[i * 2] = (byte) (v & 0xFF); out[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
            }
            return out;
        }

        static byte[] seq(double[] notes, int msEach, double vol) {
            byte[] all = new byte[0];
            for (double f : notes) {
                byte[] t = tone(f, f, msEach, vol, 0);
                byte[] merged = Arrays.copyOf(all, all.length + t.length);
                System.arraycopy(t, 0, merged, all.length, t.length);
                all = merged;
            }
            return all;
        }

        void play(String name) {
            if (muted || failed) return;
            final byte[] data = clips.get(name);
            if (data == null) return;
            pool.execute(() -> {
                try {
                    Clip clip = AudioSystem.getClip();
                    clip.open(FMT, data, 0, data.length);
                    clip.addLineListener(ev -> { if (ev.getType() == LineEvent.Type.STOP) clip.close(); });
                    clip.start();
                } catch (Throwable t) { failed = true; }
            });
        }
    }

    // ================================================================== level self-check
    /** Verifies every area: tiles are solid/open as expected and everything is reachable. */
    static boolean checkLevels() {
        boolean ok = true;
        for (int ai = 0; ai < AREAS.length; ai++) {
            Area a = AREAS[ai];
            if (a.map.length != ROWS) { System.out.println("Area " + ai + ": wrong row count"); ok = false; continue; }
            for (int y = 0; y < ROWS; y++) if (a.map[y].length() != COLS) { System.out.println("Area " + ai + " row " + y + ": width " + a.map[y].length()); ok = false; }
            boolean[][] seen = new boolean[ROWS][COLS];
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(new int[]{1, 3}); seen[3][1] = true;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                int[][] d = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] dd : d) {
                    int nx = c[0] + dd[0], ny = c[1] + dd[1];
                    if (nx < 0 || ny < 0 || nx >= COLS || ny >= ROWS || seen[ny][nx] || solidChar(tileAt(a, nx, ny))) continue;
                    seen[ny][nx] = true; q.add(new int[]{nx, ny});
                }
            }
            List<int[]> pts = new ArrayList<>();
            for (int[] e : a.echoes) pts.add(new int[]{e[0], e[1], 0});
            for (int[] s : a.slimes) pts.add(new int[]{s[0], s[1], 1});
            pts.add(new int[]{a.portalX, a.portalY, 2}); pts.add(new int[]{a.npcX, a.npcY, 3});
            String[] kinds = {"echo", "slime", "portal", "npc"};
            for (int[] p : pts)
                if (solidChar(tileAt(a, p[0], p[1])) || !seen[p[1]][p[0]]) { System.out.println("Area " + ai + ": " + kinds[p[2]] + " at " + p[0] + "," + p[1] + " is blocked/unreachable"); ok = false; }
            if (a.boss && (solidChar(tileAt(a, 8, 6)) || !seen[6][8])) { System.out.println("Area " + ai + ": boss spawn blocked"); ok = false; }
        }
        System.out.println(ok ? "Level check: OK" : "Level check: PROBLEMS FOUND");
        return ok;
    }

    // ================================================================== main
    static BufferedImage makeIcon() {
        BufferedImage ic = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = ic.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(32, 32), 32, new float[]{0f, 1f}, new Color[]{new Color(255, 220, 120, 200), new Color(255, 220, 120, 0)}));
        g.fillRect(0, 0, 64, 64);
        g.setPaint(new GradientPaint(0, 8, new Color(255, 248, 200), 0, 56, new Color(240, 170, 50)));
        g.fill(diamond(32, 32, 14, 24));
        g.dispose();
        return ic;
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--check")) { System.exit(checkLevels() ? 0 : 1); return; }
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Echo Path");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setIconImage(makeIcon());
            EchoPath game = new EchoPath();
            frame.add(game);
            frame.pack();
            frame.setMinimumSize(new Dimension(640, 480));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            game.requestFocusInWindow();
        });
    }
}
