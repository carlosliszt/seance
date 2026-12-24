# ⛧ seance

**Test Bukkit plugins with players that aren't there.** Your tests start a real server, from 1.8 to
26.4, connect players to it over the network and check what each one sees.

![Java 17](https://img.shields.io/badge/Java-17-8b0000?style=flat-square)
![Minecraft 1.8 to 26.4](https://img.shields.io/badge/Minecraft-1.8_%E2%86%92_26.4-8b0000?style=flat-square)
![JUnit 5](https://img.shields.io/badge/JUnit-5-8b0000?style=flat-square)
![MIT](https://img.shields.io/badge/license-MIT-8b0000?style=flat-square)

<p align="center">
  <img src="docs/demo.gif" alt="A test runs on the left while its player, Bob, does each step in the game on the right: walks to the vault and is refused, talks to the recruiter, replaces a block, creates a clan and enters the vault"><br>
  <sub>A test with pauses between the steps, watched from inside the server.</sub>
</p>

```java
@PluginTest("build/libs/clans.jar")
class ClansTest {

    @Test
    void acceptsAnInvitation(TestServer server) {
        TestPlayer bob = server.join("Bob");
        TestPlayer ana = server.join("Ana");

        bob.run("/clan create ABC");
        bob.run("/clan invite Ana");
        ana.expectMessage("Bob invited you to ABC");

        ana.run("/clan menu");
        ana.expectMenu("Clan invitation").click("Accept");

        bob.expectMessage("Ana joined the clan");
        ana.expectSidebar("Tag: ABC");
    }
}
```

- **Nothing is simulated on the server:** NMS, packets, schedulers and other plugins work as they do in production.
- **No sleeps:** every `expect` waits for the answer and continues as soon as it arrives.
- **One test, every version:** the same code runs on any of them. Only the jar of the server changes.
- **Useful failures:** the error shows the last things the player received and the menu that was open.
- **Clean runs:** each test class gets a new server, in its own folder and on a free port.

## Setup

```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    testImplementation 'com.github.carlosliszt:seance:1.1.0'
    testImplementation 'org.junit.jupiter:junit-jupiter:5.10.2'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher:1.10.2'
}

test {
    dependsOn jar
    useJUnitPlatform()
    systemProperty 'seance.server', 'C:/servers/paper-1.8.8.jar'
    systemProperty 'seance.java', 'C:/java/jdk8'
    systemProperty 'seance.eula', 'true'
}
```

| Setting | Variable | |
|---|---|---|
| `seance.server` | `SEANCE_SERVER` | Jar of the server. Without it, the tests are skipped |
| `seance.java` | `SEANCE_JAVA` | Java that runs the server (see below). The default is the one running the tests |
| `seance.eula` | `SEANCE_EULA` | `true` if you accept the [Minecraft EULA](https://aka.ms/MinecraftEULA) |

seance doesn't download servers or accept the EULA for you. On its first start, Paper itself downloads the original
server and patches it. The result is kept in `~/.seance`, so the next starts are faster.

### Versions

The version is found by asking the server, so there is nothing to configure. Your tests always run on Java 17 or newer,
but each server needs its own:

| Server | Java |
|---|---|
| 1.8 to 1.16.5 | 8 |
| 1.17 to 1.20.4 | 17 |
| 1.20.5 to 1.21.11 | 21 |
| 26.1 to 26.4.1 | 25 |

Texts of the game that are not from the chat, such as death messages, come as the key of their translation.

## What a player can do

| | |
|---|---|
| `run`, `say`, `complete` | Commands, chat and tab completion |
| `expectMessage`, `expectNoMessage`, `expectTitle`, `expectActionBar`, `expectBossBar` | What was written to the player |
| `expectMessage(...).click(...)`, `.getHover(...)` | Texts that run a command or show another text |
| `expectMenu`, `openInventory` | Menus and the inventory (see below) |
| `expectItem`, `getInventory`, `hold`, `useItem`, `dropItem` | Items being carried |
| `walkTo`, `look`, `lookAt`, `expectAt` | Regions, portals and teleports |
| `sneak`, `sprint`, `jump` | Moving in other ways, with `stopSneaking` and `stopSprinting` |
| `expectEntity`, `expectEntityAt`, `getEntities` | Players, mobs, NPCs and holograms, with `attack`, `interact` and `expectGone` |
| `breakBlock`, `placeBlock`, `hitBlock`, `clickBlock` | Blocks, checked with `expectBroken`, `expectPlaced` and the opposite of each |
| `writeSign`, `writeBook`, `signBook`, `expectBook` | Signs and books |
| `listenTo`, `sendPluginMessage`, `expectPluginMessage` | Data exchanged with mods |
| `expectSidebar`, `getSidebar` | The scoreboard |
| `expectTab`, `getTab`, `expectTabHeader`, `expectTabFooter` | The list of players, in the order of the game |
| `expectSound`, `expectNoSound` | Sounds, with their volume and pitch |
| `expectEffect`, `expectEffectEnd`, `getEffects` | Effects of potions |
| `expectGameMode`, `expectLevel`, `getExperience`, `expectFood`, `getHealth` | The state of the player |
| `expectKick`, `respawn`, `getX` | The rest |

A part of a text is enough to find it. Messages, titles, sounds and menus are returned only once, so the same command can
be repeated and checked again.

### With colors

Colors only matter when the wanted text has them:

```java
bob.expectMessage("Clan ABC created");
bob.expectMessage("§aClan §lABC");
ana.expectMenu("Clan invitation").click("§aAccept");
ana.expectTab("§6[ABC] §fBob");
```

This works in every `expect` that looks for a text, and with the text of an item in a menu. Texts are returned without
colors, and `getColoredText`, `getColoredName` and `getColoredLore` return them with codes. Colors that are not in the old
list are written as `§x§f§f§8§0§0§0`.

### Around the screen

```java
BossBar bar = bob.expectBossBar("Event");
bar.expectProgress(0.5f);
bar.expectGone();

assertEquals(2, bob.expectSound("levelup").pitch(), 0.05);
assertEquals(new Effect("speed", 2, 30), bob.expectEffect("speed"));
```

The names of the sounds changed in 1.9 and 1.13, so a part that is in all of them works in more versions. In 1.8 the boss
bars are the dragons and withers that plugins show with a name.

### In the world

```java
assertFalse(bob.walkTo(7.5, 101, 0.5));
bob.expectMessage("Only members enter the vault");

bob.expectEntity("Recruiter").interact();
bob.expectMessage("Do you want to join a clan?");

bob.breakBlock(2, 101, 1);
bob.expectBroken(2, 101, 1);
bob.placeBlock("Wall", 2, 101, 1);
bob.expectPlaced(2, 101, 1);
```

`walkTo` goes in a straight line at the speed of a player. It returns `false` if the server moved the player before the
end, because of a wall, a portal or a plugin. Hits and clicks have the same reach as in the game.

### In menus

```java
Menu chest = bob.expectMenu("Bank");
chest.shiftClick(chest.findCarried("Emerald"));
chest.click("Emerald");
chest.expectCursor("Emerald");
chest.drag(9, 10);
```

There are also `rightClick`, `swap`, `drop`, `dropAll`, `clickOutside` and, for anvils, `rename`.

The server has `console`, `op`, `expectLog`, `clearLog`, `getVersion` and `getDirectory`.

## Preparing the server

For configuration files, more plugins or environment variables, register the extension yourself:

```java
@RegisterExtension
static final SeanceExtension SERVER = SeanceExtension.with(server -> server
        .plugin(Path.of("build/libs/clans.jar"))
        .plugin(Path.of("libs/ProtocolLib.jar"))
        .file("plugins/Clans/config.yml", "max-members: 2")
        .environment("DATABASE_PORT", "3307")
        .behindBungeeCord());
```

Without JUnit, use `TestServer.builder()` and close the server at the end.

### One server for several classes

Starting the server is the slowest part. Classes that use the same plugins can share one, by giving it a name:

```java
@PluginTest(value = "build/libs/clans.jar", server = "clans")
class ClansTest {
```

When you register the extension yourself, keep it in a constant and use it in each class:

```java
class Servers {
    static final SeanceExtension CLANS = SeanceExtension.shared("clans", server -> server
            .plugin(Path.of("build/libs/clans.jar"))
            .file("plugins/Clans/config.yml", "max-members: 2"));
}
```

The first class starts the server and JUnit stops it at the end. Players leave after each test, but the world and what the
plugins saved stay, so a class can find what another one left. Shared classes can't run in parallel. The folder is
`build/seance/<name>`.

After a run, the server stays in `build/seance/<test class>`. `console.log` has its output, and `players` has everything
seen by each player of a failed test, even if they had already left.

## Trying the example

[example](example) has the plugin above and its tests:

```
./gradlew build -Pseance.server=/path/to/paper-1.8.8.jar -Pseance.java=/path/to/jdk8 -Pseance.eula=true
```

The plugin is compiled once, for 1.8, and the same tests pass on newer servers.

### On GitHub Actions

[This workflow](.github/workflows/build.yml) runs the tests on six versions of Paper. It checks the hash of each download
and fails if a test was skipped. Copying it means accepting the EULA in your own project.

## Inside the library

| Package | |
|---|---|
| `server` | Starts, prepares and stops the server |
| `player`, `inventory`, `world` | What a test uses: players, messages, menus, items, entities and blocks |
| `junit` | The JUnit extension |
| `client` | The connection of a player: login, configuration and game |
| `protocol` | How packets, items, texts and the scoreboard are written in each version |

Packet numbers, item components and names of sounds are in text files with only what changed in each version:
[packets.txt](library/src/main/resources/io/github/carlosliszt/seance/protocol/packet/packets.txt),
[components.txt](library/src/main/resources/io/github/carlosliszt/seance/protocol/item/components.txt) and
[sounds.txt](library/src/main/resources/io/github/carlosliszt/seance/protocol/sound/sounds.txt).

## Limitations

- The server runs in offline mode. Snapshots and versions newer than 26.4.1 are refused.
- Players don't know the blocks of the world. They don't fall or go around walls, so `walkTo` needs the height, and flying
  is allowed on the server. A jump ends at the same height. Of the blocks, only the changes are seen.
- `breakBlock` leaves the time to the server, so hard blocks take as long as they do for a player.
- Being pushed by a hit or an explosion doesn't move the player.
- Sounds that the game plays by itself, such as the ones of the own steps, are not heard.
- Starting a server takes some seconds. For rules that don't depend on it, use plain unit tests or
  [MockBukkit](https://github.com/MockBukkit/MockBukkit).
- Players only connect to this computer. This can't be used to send bots to other servers.

## License

[MIT](LICENSE)
