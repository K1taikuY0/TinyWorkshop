package cn.craftwork.industry;

import cn.craftwork.*;

import cn.craftwork.rules.Breeding;
import cn.craftwork.rules.Crafting;
import cn.craftwork.rules.Production;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/** Only this class knows the stations.yml layout. Keep 0.1.0 field names and detached helpers. */
final class StationStore {
    private final Path file;

    StationStore(Path file) { this.file = file; }

    List<Stations.Node> load(long now) throws IOException, InvalidConfigurationException {
        if (Files.notExists(file)) return List.of();
        var data = new YamlConfiguration();
        data.load(file.toFile());
        var nodes = new ArrayList<Stations.Node>();
        var positions = new HashSet<String>();
        for (String id : data.getKeys(false)) {
            String prefix = id + ".";
            try {
                String kind = data.getString(prefix+"kind", "");
                if (!Helpers.station(kind)) throw new IllegalArgumentException("工位类型未知");
                UUID owner = UUID.fromString(data.getString(prefix+"owner", ""));
                var node = new Stations.Node(kind, owner, now);
                node.token = id;
                node.position = data.getString(prefix+"position", "");
                node.product = data.getString(prefix+"product", node.product);
                node.level = data.getInt(prefix+"level", 1);
                node.style = Helpers.Style.parse(data.getString(prefix+"style","basic"));
                node.plan = Assembly.valueOf(data.getString(prefix+"plan","lamp").toUpperCase(Locale.ROOT));
                node.supply = data.getString(prefix+"supply","");
                node.paused = data.getBoolean(prefix+"paused",false);
                node.reserve = data.getInt(prefix+"reserve",0);
                node.stove = data.getBoolean(prefix+"stove",false);
                node.cursor = data.getInt(prefix+"cursor",0);
                if(!node.supply.isEmpty())UUID.fromString(node.supply);
                node.limit = data.getInt(prefix+"limit", 0);
                if(data.contains(prefix+"solar"))node.solar=Settings.n(data,prefix+"solar",0,Solar.CAP);
                node.charge = data.getInt(prefix+"charge", 0);
                node.store = new Production.Stock(data.getInt(prefix+"stock", 0), data.getLong(prefix+"tick", now));
                if (node.solar!=0&&!kind.equals("hammer") || node.level < 1 || node.limit < 0 || node.charge < 0 || node.store.count() > 1024 ||
                        node.plan!=Assembly.LAMP&&(!kind.equals("assembler")||!Assembly.LIMITS.contains(node.limit)) ||
                        node.style!=Helpers.Style.BASIC&&!Helpers.helper(kind) ||
                        !node.supply.isEmpty()&&!kind.equals("assembler") ||
                        !kind.equals("depot")&&(node.paused||node.reserve!=0||node.stove||node.cursor!=0) ||
                        node.reserve!=0&&node.reserve!=8&&node.reserve!=16 ||
                        node.cursor<0||node.cursor>=Supplies.DISHES.size() ||
                        !Helpers.valid(kind,node.product))
                    throw new IllegalArgumentException("工位数据超出范围");
                if (!node.position.isEmpty()) {
                    String[] location = node.position.split(":", -1);
                    if (location.length != 4 || !positions.add(node.position))
                        throw new IllegalArgumentException("工位坐标无效或重复");
                    UUID.fromString(location[0]);
                    for (int i=1;i<=3;i++) Integer.parseInt(location[i]);
                }
                nodes.add(node);
            } catch (IllegalArgumentException ex) {
                throw new IOException("工位记录无效 " + id, ex);
            }
        }
        return List.copyOf(nodes);
    }

    void save(Collection<Stations.Node> records) throws IOException {
        var data = new YamlConfiguration();
        for (var node : records) {
            String prefix = node.token + ".";
            data.set(prefix+"owner", node.owner.toString());
            data.set(prefix+"kind", node.kind);
            data.set(prefix+"position", node.position);
            data.set(prefix+"product", node.product);
            data.set(prefix+"level", node.level);
            data.set(prefix+"stock", node.store.count());
            data.set(prefix+"tick", node.store.tick());
            data.set(prefix+"charge", node.charge);
            if(node.solar>0)data.set(prefix+"solar",node.solar);
            data.set(prefix+"limit", node.limit);
            if(!node.supply.isEmpty())data.set(prefix+"supply",node.supply);
            if(node.paused)data.set(prefix+"paused",true);
            if(node.stove)data.set(prefix+"stove",true);
            if(node.reserve!=0)data.set(prefix+"reserve",node.reserve);
            if(node.cursor!=0)data.set(prefix+"cursor",node.cursor);
            if(node.plan!=Assembly.LAMP)data.set(prefix+"plan",node.plan.key());
            if(node.style!=Helpers.Style.BASIC)data.set(prefix+"style",node.style.name().toLowerCase(Locale.ROOT));
        }
        Path tmp = Files.createTempFile(file.toAbsolutePath().getParent(), "stations-", ".tmp");
        try {
            Files.writeString(tmp, data.saveToString());
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
