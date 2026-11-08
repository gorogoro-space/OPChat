package space.gorogoro.opchat;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/*
 * OPChat
 * @license    GPL-3.0
 * @copyright  Copyright gorogoro.space 2021
 * @author     kubotan
 * @see        <a href="https://gorogoro.space">Gorogoro Server.</a>
 */
public class OPChat extends JavaPlugin implements Listener {

  // config.yml の opon-expire-days が無いときの日数
  private static final int DEFAULT_EXPIRE_DAYS = 31;
  private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

  // /opoff で OP を外した人と、外した日時(ミリ秒)
  private final Map<UUID, Long> opoffPlayers = new HashMap<>();
  // /opon で戻せる期間(ミリ秒)。起動時に config.yml から読む
  private long expireMillis;

  // config.yml の書き込み専用スレッド
  private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor(r -> new Thread(r, "OPChat-Save"));
  // 書き込み待ちの config.yml の内容(null なら書き込み待ちなし)
  private final AtomicReference<String> pendingConfigYaml = new AtomicReference<>();

  /**
   * JavaPlugin method onEnable.
   */
  @Override
  public void onEnable() {
    try {
      loadConfig();
      getServer().getPluginManager().registerEvents(this, this);
      getLogger().info("The Plugin Has Been Enabled!");
    } catch (Exception e) {
      logStackTrace(e);
    }
  }

  /**
   * JavaPlugin method onCommand.
   */
  public boolean onCommand( CommandSender sender, Command command, String label, String[] args) {
    // Return true:Success false:Show the usage set in plugin.yml
    try{
      // /opon は OP を外した本人が使うため、OP の判定より先に処理する
      if(command.getName().equals("opon")) {
        opOn(sender);
        return true;
      }

      if(!sender.isOp()) {
        return true;
      }

      if(command.getName().equals("opoff")) {
        opOff(sender);
        return true;
      }

      if(args.length <= 0){
        return true;
      }

      if(command.getName().equals("o")) {
        for(Player p: getServer().getOnlinePlayers()) {
          if(!p.isOp()) {
            continue;
          }

          p.sendMessage(
            ChatColor.AQUA
            + "[OP] "
            + ChatColor.RESET
            + sender.getName()
            + ChatColor.GREEN
            + ": "
            + ChatColor.RESET
            +  String.join(" ", args)
          );
        }
      } else if(command.getName().equals("url")) {
        if(sender.isOp()) {
          for(Player p: getServer().getOnlinePlayers()) {
            p.sendMessage(
              sender.getName()
              + ChatColor.GREEN
              + ": "
              + ChatColor.RESET
              +  String.join(" ", args)
            );
          }
        }
      }

    }catch(Exception e){
      logStackTrace(e);
    }
    return true;
  }

  /**
   * JavaPlugin method onDisable.
   */
  @Override
  public void onDisable() {
    try {
      // 書き込み待ちがすべて終わるまで待つ
      saveExecutor.shutdown();
      try {
        if(!saveExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
          getLogger().severe("config.yml の書き込みが時間内に終わりませんでした。");
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      getLogger().info("The Plugin Has Been Disabled!");
    } catch (Exception e) {
      logStackTrace(e);
    }
  }

  /**
   * /opoff で OP を外している人に、ログインのたびに OFF であることと残り日数を知らせる
   */
  @EventHandler
  public void onPlayerJoin(PlayerJoinEvent event) {
    try {
      Player player = event.getPlayer();
      UUID uuid = player.getUniqueId();
      Long offTime = opoffPlayers.get(uuid);
      if(offTime == null) {
        return;
      }
      // 管理者などがすでに OP に戻している場合は、何も出さずに記録を消す
      if(player.isOp()) {
        removeOpoffPlayer(uuid);
        return;
      }
      long remainMillis = offTime + expireMillis - System.currentTimeMillis();
      if(remainMillis <= 0) {
        removeOpoffPlayer(uuid);
        player.sendMessage(ChatColor.RED + "期限が切れたため /opon で OP に戻せません。管理者に依頼してください。");
        getLogger().info(player.getName() + " の /opon の期限が切れたため、記録を消しました。");
        return;
      }
      long remainDays = remainMillis / DAY_MILLIS;
      String remainText = remainDays >= 1 ? "残り " + remainDays + " 日" : "残り1日未満";
      player.sendMessage(ChatColor.YELLOW + "OP権限がOFFです。" + ChatColor.GRAY + "(/opon で戻せます。" + remainText + ")");
    } catch (Exception e) {
      logStackTrace(e);
    }
  }

  /**
   * /opoff で自分の OP を外し、/opon で戻せるように記録する
   */
  private void opOff(CommandSender sender) {
    if(!(sender instanceof Player)) {
      sender.sendMessage("このコマンドはプレイヤーのみ実行できます。");
      return;
    }
    Player player = (Player) sender;
    opoffPlayers.put(player.getUniqueId(), System.currentTimeMillis());
    saveOpoffPlayers();
    requestSaveConfig();
    player.setOp(false);
    player.sendMessage(ChatColor.AQUA + "OP権限を OFF にしました。" + ChatColor.GRAY + "(/opon で戻せます。期限は " + (expireMillis / DAY_MILLIS) + " 日)");
    getLogger().info(player.getName() + " が /opoff で OP 権限を外しました。");
  }

  /**
   * /opoff で OP を外した本人だけ、期限内なら OP に戻す
   * 記録の無い人が実行しても何も起きない
   */
  private void opOn(CommandSender sender) {
    if(!(sender instanceof Player)) {
      return;
    }
    Player player = (Player) sender;
    UUID uuid = player.getUniqueId();
    Long offTime = opoffPlayers.get(uuid);
    if(offTime == null) {
      return;
    }
    removeOpoffPlayer(uuid);
    if(System.currentTimeMillis() >= offTime + expireMillis) {
      player.sendMessage(ChatColor.RED + "期限が切れたため /opon で OP に戻せません。管理者に依頼してください。");
      getLogger().info(player.getName() + " の /opon の期限が切れたため、記録を消しました。");
      return;
    }
    player.setOp(true);
    player.sendMessage(ChatColor.AQUA + "OP権限を ON にしました。");
    getLogger().info(player.getName() + " が /opon で OP 権限を戻しました。");
  }

  /**
   * 起動時に config.yml を読み込む
   * config.yml が無ければ jar 内の config.yml をコピーする
   * 既存の config.yml に opon-expire-days が無ければ既定値を書き込み、以前の /opchatoff の項目は消す
   */
  private void loadConfig() {
    saveDefaultConfig();
    FileConfiguration config = getConfig();
    boolean changed = false;

    if(!config.isSet("opon-expire-days")) {
      config.set("opon-expire-days", DEFAULT_EXPIRE_DAYS);
      changed = true;
    }
    int expireDays = config.getInt("opon-expire-days");
    if(!config.isInt("opon-expire-days") || expireDays < 1) {
      getLogger().warning("config.yml の opon-expire-days は 1 以上の整数にしてください。" + DEFAULT_EXPIRE_DAYS + " 日として扱います。");
      expireDays = DEFAULT_EXPIRE_DAYS;
    }
    expireMillis = expireDays * DAY_MILLIS;

    // 以前の /opchatoff で使っていた項目
    for(String oldPath: new String[] {"off-players", "notified-players"}) {
      if(config.isSet(oldPath)) {
        config.set(oldPath, null);
        changed = true;
      }
    }

    opoffPlayers.clear();
    ConfigurationSection section = config.getConfigurationSection("opoff-players");
    if(section != null) {
      for(String key: section.getKeys(false)) {
        try {
          opoffPlayers.put(UUID.fromString(key), section.getLong(key));
        } catch (IllegalArgumentException ignored) {
        }
      }
    }

    if(changed) {
      requestSaveConfig();
    }
  }

  /**
   * 記録を消して config.yml に書き込む
   */
  private void removeOpoffPlayer(UUID uuid) {
    opoffPlayers.remove(uuid);
    saveOpoffPlayers();
    requestSaveConfig();
  }

  /**
   * opoffPlayers を config.yml の内容(メモリ上)へ反映する
   */
  private void saveOpoffPlayers() {
    FileConfiguration config = getConfig();
    config.set("opoff-players", null);
    opoffPlayers.entrySet().stream()
      .sorted(Map.Entry.comparingByKey())
      .forEach(e -> config.set("opoff-players." + e.getKey(), e.getValue()));
  }

  /**
   * 現在の config.yml の内容を専用スレッドで書き込む
   * getConfig() へのアクセスはメインスレッドで行い、ファイルの書き込みだけを専用スレッドに任せる
   * 書き込み待ちが残っている間に呼ばれた場合は、最新の内容で 1 回にまとめて書き込む
   */
  private void requestSaveConfig() {
    String yaml = getConfig().saveToString();
    if(pendingConfigYaml.getAndSet(yaml) != null) {
      return;
    }
    File dataFolder = getDataFolder();
    saveExecutor.execute(() -> {
      String latestYaml = pendingConfigYaml.getAndSet(null);
      try {
        dataFolder.mkdirs();
        Files.writeString(new File(dataFolder, "config.yml").toPath(), latestYaml, StandardCharsets.UTF_8);
      } catch (IOException e) {
        getLogger().severe("config.yml の書き込みに失敗しました: " + e.getMessage());
      }
    });
  }

  /**
   * Output stack trace to log file.
   * @param Exception Exception
   */
  private void logStackTrace(Exception e){
      StringWriter sw = new StringWriter();
      PrintWriter pw = new PrintWriter(sw);
      e.printStackTrace(pw);
      pw.flush();
      getLogger().warning(sw.toString());
  }
}
