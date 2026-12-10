package top.mrxiaom.hologram.vector.displays;

import com.google.common.collect.Lists;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.Location;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.mrxiaom.hologram.vector.displays.utils.joml.Vector3f;
import top.mrxiaom.hologram.vector.displays.hologram.*;
import top.mrxiaom.hologram.vector.displays.ui.EnumAlign;
import top.mrxiaom.hologram.vector.displays.ui.HologramFont;
import top.mrxiaom.hologram.vector.displays.ui.SimpleTerminal;
import top.mrxiaom.hologram.vector.displays.ui.api.Element;
import top.mrxiaom.hologram.vector.displays.ui.api.Terminal;
import top.mrxiaom.hologram.vector.displays.ui.event.HoverStateChange;
import top.mrxiaom.hologram.vector.displays.ui.widget.Button;
import top.mrxiaom.hologram.vector.displays.ui.widget.Label;
import top.mrxiaom.hologram.vector.displays.ui.widget.Triangle;
import top.mrxiaom.hologram.vector.displays.utils.HologramUtils;
import top.mrxiaom.hologram.vector.displays.utils.TrianglePointOrder;
import top.mrxiaom.hologram.vector.displays.utils.TriangleUtils;

import java.lang.reflect.Constructor;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class Commands implements CommandExecutor, TabCompleter {
    private final VectorDisplays plugin;
    private final List<String> rootCommands = new ArrayList<>();
    private SimpleTerminal terminal;
    private Label animatedLabel;
    private CommandExecutor extraExecutor;
    private TabCompleter extraCompleter;
    protected Commands(VectorDisplays plugin) {
        this.plugin = plugin;
        PluginCommand command = plugin.getCommand("vectordisplays");
        if (command == null) {
            throw new IllegalStateException("无法初始化命令 /vectordisplays");
        }
        rootCommands.add("measure");
        rootCommands.add("test");
        rootCommands.add("reload");

        try {
            Class<?> type = Class.forName("top.mrxiaom.hologram.vector.displays.lab.TestCommands");
            Constructor<?> constructor = type.getConstructor(VectorDisplays.class, List.class);
            Object test = constructor.newInstance(plugin, rootCommands);
            if (test instanceof CommandExecutor) extraExecutor = (CommandExecutor) test;
            if (test instanceof TabCompleter) extraCompleter = (TabCompleter) test;
        } catch (Throwable ignored) {
        }

        command.setExecutor(this);
        command.setTabCompleter(this);
        plugin.getScheduler().runTaskTimer(new Runnable() {
            private int index = 0;
            private boolean direction = false;
            @Override
            public void run() {
                if (animatedLabel == null) {
                    index = 0;
                    direction = false;
                } else {
                    String text = "这是一个测试用的 Animated Label 123";
                    int length = text.length();
                    animatedLabel.setText(Component.text(text.substring(0, index)));
                    animatedLabel.update();
                    if (direction) {
                        if (--index < 0) {
                            index = 0;
                            direction = false;
                        }
                    } else {
                        if (++index > length) {
                            index = length;
                            direction = true;
                        }
                    }
                }
            }
        }, 5L, 5L);
    }
    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String l, @NotNull String[] args) {
        if (extraExecutor != null) {
            if (extraExecutor.onCommand(sender, command, l, args)) return true;
        }
        if (args.length > 1 && "measure".equalsIgnoreCase(args[0]) && sender.hasPermission("vectordisplays.measure")) {
            StringJoiner joiner = new StringJoiner(" ");
            for (int i = 1; i < args.length; i++) {
                joiner.add(args[i]);
            }
            sender.sendMessage("长度: " + HologramFont.getTextRenderer().getWidth(Component.text(joiner.toString())));
            return true;
        }
        if (args.length >= 1 && "test".equalsIgnoreCase(args[0]) && sender.hasPermission("vectordisplays.test")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("该命令只能由玩家执行");
                return true;
            }
            double terminalWidth = 100;
            int startIndex;
            if (args.length > 1) {
                try {
                    terminalWidth = Double.parseDouble(args[1]);
                    startIndex = 2;
                } catch (NumberFormatException e) {
                    startIndex = 1;
                }
            } else {
                startIndex = 1;
            }
            boolean mount = false;
            for (int i = startIndex; i < args.length; i++) {
                if (args[i].equals("--mount")) {
                    mount = true;
                }
            }
            if (!Double.isFinite(terminalWidth) || terminalWidth <= 0) {
                sender.sendMessage("测试面板宽度必须是有限的正数");
                return true;
            }
            if (terminal != null) {
                TerminalManager.inst().destroy(terminal);
                if (args.length == 1) {
                    sender.sendMessage("已移除测试面板");
                    return true;
                }
            }
            Location eyeLocation = player.getEyeLocation().clone();
            eyeLocation.setPitch(0);
            Location loc = player.getLocation().clone().add(0, 0.75, 0).add(eyeLocation.getDirection().multiply(1.5));
            terminal = new SimpleTerminal(RenderMode.NEARBY, "vectordisplays_test", loc, terminalWidth, 50.0);
            SimpleTerminal created = terminal;
            terminal.setOnPostDispose(() -> {
                if (terminal == created) {
                    terminal = null;
                    animatedLabel = null;
                }
            });
            terminal.setRotation(mount ? 0.0f : 180.0f - eyeLocation.getYaw(), 0);
            double height = HologramUtils.LINE_HEIGHT;

            TextComponent space = Component.text("  ");
            Consumer<Label> leftTop = label -> {
                label.setAlign(EnumAlign.LEFT_TOP);
                label.setBackgroundColor(0xFFFF0000);
                label.setTextAlignment(TextDisplay.TextAlignment.LEFT);
                label.setScale(0.25f);
            };
            terminal.addElement(new Label("left-top"), label -> {
                leftTop.accept(label);
                label.setText(space);
                label.setPos(0, 0);
            });
            terminal.addElement(new Label("left-top-1"), label -> {
                leftTop.accept(label);
                label.setText(Component.text("中"));
                label.setPos(0, height * 1 * 0.25);
            });
            terminal.addElement(new Label("left-top-1-alt"), label -> {
                leftTop.accept(label);
                int width = HologramFont.getTextRenderer().getWidth("中");
                label.setText(Component.text(width));
                label.setPos(30, height * 1 * 0.25);
            });
            terminal.addElement(new Label("left-top-2"), label -> {
                leftTop.accept(label);
                label.setText(Component.text("中文"));
                label.setPos(0, height * 2 * 0.25);
            });
            terminal.addElement(new Label("left-top-2-alt"), label -> {
                leftTop.accept(label);
                int width = HologramFont.getTextRenderer().getWidth("中文");
                label.setText(Component.text(width));
                label.setPos(30, height * 2 * 0.25);
            });
            terminal.addElement(new Label("left-top-3"), label -> {
                leftTop.accept(label);
                label.setText(Component.text("中文字"));
                label.setPos(0, height * 3 * 0.25);
            });
            terminal.addElement(new Label("left-top-3-alt"), label -> {
                leftTop.accept(label);
                int width = HologramFont.getTextRenderer().getWidth("中文字");
                label.setText(Component.text(width));
                label.setPos(30, height * 3 * 0.25);
            });

            Consumer<Label> leftCenter = label -> {
                label.setAlign(EnumAlign.LEFT_CENTER);
                label.setBackgroundColor(0xFF00FFFF);
                label.setTextAlignment(TextDisplay.TextAlignment.LEFT);
                label.setScale(0.25f);
            };
            terminal.addElement(new Label("left-center"), label -> {
                leftCenter.accept(label);
                label.setText(space);
                label.setPos(0, 0);
            });
            terminal.addElement(animatedLabel = new Label("left-animated"), label -> {
                leftCenter.accept(label);
                label.setText(Component.empty());
                label.setPos(0, height * 0.25);
            });

            Consumer<Label> leftBottom = label -> {
                label.setAlign(EnumAlign.LEFT_BOTTOM);
                label.setBackgroundColor(0xFFFF0000);
                label.setTextAlignment(TextDisplay.TextAlignment.LEFT);
                label.setScale(0.25f);
            };
            terminal.addElement(new Label("left-bottom"), label -> {
                leftBottom.accept(label);
                label.setText(space);
                label.setPos(0, 0);
            });
            terminal.addElement(new Label("left-bottom-1"), label -> {
                leftBottom.accept(label);
                label.setText(Component.text("English"));
                label.setPos(0, height * 3 * -0.25);
            });
            terminal.addElement(new Label("left-bottom-2"), label -> {
                leftBottom.accept(label);
                label.setText(Component.text("中文 English"));
                label.setPos(0, height * 2 * -0.25);
            });
            terminal.addElement(new Label("left-bottom-3"), label -> {
                leftBottom.accept(label);
                label.setText(Component.text("中 English 混合 " + HologramFont.getTextRenderer().getWidth(Component.space())));
                label.setPos(0, height * 1 * -0.25);
            });

            Consumer<Label> rightTop = label -> {
                label.setAlign(EnumAlign.RIGHT_TOP);
                label.setBackgroundColor(0xFFFF0000);
                label.setTextAlignment(TextDisplay.TextAlignment.RIGHT);
                label.setScale(0.25f);
            };
            terminal.addElement(new Label("right-top"), label -> {
                rightTop.accept(label);
                label.setText(space);
                label.setPos(0, 0);
            });
            terminal.addElement(new Label("right-top-1"), label -> {
                rightTop.accept(label);
                label.setText(Component.text("中"));
                label.setPos(0, height * 1 * 0.25);
            });
            terminal.addElement(new Label("right-top-2"), label -> {
                rightTop.accept(label);
                label.setText(Component.text("中文"));
                label.setPos(0, height * 2 * 0.25);
            });
            terminal.addElement(new Label("right-top-3"), label -> {
                rightTop.accept(label);
                label.setText(Component.text("中文字"));
                label.setPos(0, height * 3 * 0.25);
            });
            terminal.addElement(new Label("right-center"), label -> {
                label.setAlign(EnumAlign.RIGHT_CENTER);
                label.setBackgroundColor(0xFF00FFFF);
                label.setTextAlignment(TextDisplay.TextAlignment.RIGHT);
                label.setText(space);
                label.setScale(0.25f);
                label.setPos(0, 0);
            });
            Consumer<Label> rightBottom = label -> {
                label.setAlign(EnumAlign.RIGHT_BOTTOM);
                label.setBackgroundColor(0xFFFF0000);
                label.setTextAlignment(TextDisplay.TextAlignment.RIGHT);
                label.setScale(0.25f);
            };
            terminal.addElement(new Label("right-bottom"), label -> {
                rightBottom.accept(label);
                label.setText(space);
                label.setPos(0, 0);
            });
            terminal.addElement(new Label("right-bottom-1"), label -> {
                rightBottom.accept(label);
                label.setText(Component.text("English"));
                label.setPos(0, height * 3 * -0.25);
            });
            terminal.addElement(new Label("right-bottom-1-alt"), label -> {
                rightBottom.accept(label);
                int width = HologramFont.getTextRenderer().getWidth("English");
                label.setText(Component.text(width));
                label.setPos(-30, height * 3 * -0.25);
            });
            terminal.addElement(new Label("right-bottom-2"), label -> {
                rightBottom.accept(label);
                label.setText(Component.text("中文 English"));
                label.setPos(0, height * 2 * -0.25);
            });
            terminal.addElement(new Label("right-bottom-2-alt"), label -> {
                rightBottom.accept(label);
                int width = HologramFont.getTextRenderer().getWidth("中文 English");
                label.setText(Component.text(width));
                label.setPos(-30, height * 2 * -0.25);
            });
            terminal.addElement(new Label("right-bottom-3"), label -> {
                rightBottom.accept(label);
                label.setText(Component.text("中 English 混合 " + HologramFont.getTextRenderer().getWidth(Component.space())));
                label.setPos(0, height * 1 * -0.25);
            });
            terminal.addElement(new Label("right-bottom-3-alt"), label -> {
                rightBottom.accept(label);
                int width = HologramFont.getTextRenderer().getWidth("中 English 混合 " + HologramFont.getTextRenderer().getWidth(Component.space()));
                label.setText(Component.text(width));
                label.setPos(-30, height * 1 * -0.25);
            });

            terminal.addElement(new Label("center-top"), label -> {
                label.setAlign(EnumAlign.CENTER_TOP);
                label.setBackgroundColor(0xFF00FFFF);
                label.setTextAlignment(TextDisplay.TextAlignment.CENTER);
                label.setText(space);
                label.setScale(0.25f);
                label.setPos(0, 0);
            });
            terminal.addElement(new Label("center"), label -> {
                label.setAlign(EnumAlign.CENTER);
                label.setBackgroundColor(0xFFFF00FF);
                label.setTextAlignment(TextDisplay.TextAlignment.CENTER);
                label.setText(Component.text((int)terminal.getTextWidth() + "x" + (int)terminal.getTextHeight()));
                label.setScale(0.25f);
                label.setPos(0, 0);
            });
            terminal.addElement(new Label("unit-square"), label -> {
                Vector3f scale = TriangleUtils.textDisplayUnitSquare().getScale(new Vector3f());
                label.setScale(scale.x() * 0.1f, scale.y() * 0.1f);
                label.setBackgroundColor(0xFFFF00FF);
                label.setText(Component.space());
                label.setPos(0, 15);
            });

            terminal.addElement(new Triangle("animated-triangle"), triangle -> {
                triangle.setAlign(EnumAlign.CENTER);
                triangle.configureStyle(style -> style.setBackgroundColor(0xFF40FF80).setShadow(false));
                updateTrianglePoints(triangle, System.currentTimeMillis());
                triangle.setTimerTickEvent(element -> {
                    updateTrianglePoints(element, System.currentTimeMillis());
                    element.updateLocation();
                    element.update();
                });
            });

            BiConsumer<Double, Double> move = (rX, rY) -> {
                double[] transform = terminal.getTranslation();
                HologramUtils.add(transform, terminal.getRotatedVector(rX, rY, 0));
                terminal.setTranslation(transform);
                terminal.getHologram().update();
                for (Element<?, ?> element : terminal.getElements()) {
                    element.updateLocation();
                    element.update();
                }
            };
            Consumer<Button> directionButton = button -> {
                button.setAlign(EnumAlign.CENTER);
                button.setScale(0.25f);
                button.setOnHoverStateChange(HoverStateChange.hoverBg(0xFFFFFF00, 0x80FFFF00));
            };
            terminal.addElement(new Button("move-up"), button -> {
                directionButton.accept(button);
                button.setText(Component.text("▲"));
                button.setPos(-30, 10 - 3);
                button.setOnElementClick((meta, e) -> move.accept(0.0, 0.25));
            });
            terminal.addElement(new Button("move-down"), button -> {
                directionButton.accept(button);
                button.setText(Component.text("▼"));
                button.setPos(-30, 10 + 3);
                button.setOnElementClick((meta, e) -> move.accept(0.0, -0.25));
            });
            terminal.addElement(new Button("move-left"), button -> {
                directionButton.accept(button);
                button.setText(Component.text("◀"));
                button.setPos(-30 - 3, 10);
                button.setOnElementClick((meta, e) -> move.accept(-0.25, 0.0));
            });
            terminal.addElement(new Button("move-right"), button -> {
                directionButton.accept(button);
                button.setText(Component.text("▶"));
                button.setPos(-30 + 3, 10);
                button.setOnElementClick((meta, e) -> move.accept(0.25, 0.0));
            });

            terminal.getHologram().setInterpolationDurationTransformation(10);
            for (EntityDisplay<?> display : Terminal.resolveAllEntityDisplay(terminal)) {
                display.setInterpolationDurationTransformation(10);
            }
            animatedLabel.getEntity().setInterpolationDurationTransformation(0);

            if (mount) {
                terminal.mountTo(player, 0, -0.5f, -1f);
            }

            try {
                TerminalManager.inst().spawn(terminal);
            } catch (RuntimeException exception) {
                if (terminal == created) {
                    TerminalManager.inst().destroy(created);
                }
                plugin.getLogger().warning("测试面板初始化失败：" + exception.getMessage());
                sender.sendMessage("测试面板初始化失败，已清理实体");
                return true;
            }
            sender.sendMessage("已添加测试面板");
            return true;
        }
        if (args.length == 1 && "reload".equalsIgnoreCase(args[0]) && sender.hasPermission("vectordisplays.reload")) {
            if (terminal != null) {
                TerminalManager.inst().destroy(terminal);
            }
            plugin.reloadConfig();
            sender.sendMessage("配置文件已重载");
            return true;
        }
        return true;
    }

    private static float[] trianglePoint1(long timeMillis) {
        double phase = (timeMillis % 6000L) * (2.0 * Math.PI / 6000.0);
        return new float[] {
                (float) (14.0 + 2.0 * Math.sin(phase)),
                (float) (-16.0 + 2.0 * Math.cos(phase))
        };
    }

    private static float[] trianglePoint2(long timeMillis) {
        double phase = (timeMillis % 8000L) * (2.0 * Math.PI / 8000.0);
        return new float[] {
                (float) (12.0 + 2.0 * Math.cos(phase)),
                (float) (-6.0 + 2.0 * Math.sin(phase))
        };
    }

    private static float[] trianglePoint3(long timeMillis) {
        double phase = (timeMillis % 10000L) * (2.0 * Math.PI / 10000.0);
        return new float[] {
                (float) (30.0 + 3.0 * Math.sin(phase)),
                (float) (-11.0 + 3.0 * Math.cos(phase))
        };
    }

    private static void updateTrianglePoints(Triangle triangle, long timeMillis) {
        TrianglePointOrder.applyCounterClockwise(triangle,
                trianglePoint1(timeMillis), trianglePoint2(timeMillis), trianglePoint3(timeMillis));
    }

    private void add(CommandSender sender, List<String> list, String cmd) {
        if (sender.hasPermission("vectordisplays." + cmd)) {
            list.add(cmd);
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (extraCompleter != null) {
            List<String> list = extraCompleter.onTabComplete(sender, command, label, args);
            if (list != null) {
                return list;
            }
        }
        if (args.length >= 2 && "test".equalsIgnoreCase(args[0]) && sender.hasPermission("vectordisplays.test")) {
            List<String> flags = new ArrayList<>(List.of("--mount"));
            for (int i = 1; i < args.length - 1; i++) flags.remove(args[i]);
            return startsWith(flags, args[args.length - 1]);
        }
        if (args.length == 1) {
            List<String> list = new ArrayList<>();
            for (String rootCommand : rootCommands) {
                add(sender, list, rootCommand);
            }
            return startsWith(list, args[0]);
        }
        return Collections.emptyList();
    }
    public List<String> startsWith(Collection<String> list, String s) {
        return startsWith(null, list, s);
    }
    public List<String> startsWith(String[] addition, Collection<String> list, String s) {
        if (list.isEmpty()) return Collections.emptyList();
        String s1 = s.toLowerCase();
        List<String> stringList = new ArrayList<>(list);
        if (addition != null) stringList.addAll(0, Lists.newArrayList(addition));
        stringList.removeIf(it -> !it.toLowerCase().startsWith(s1));
        return stringList;
    }
}
