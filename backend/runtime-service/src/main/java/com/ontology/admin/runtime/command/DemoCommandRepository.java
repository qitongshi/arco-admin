/**
 * demo 命令仓储（内存可变副本）。
 *
 * <p>从 demo-data.json 载入到可变的 Map/List 结构；所有写操作在内存副本上进行，
 * 并同步更新查询仓储持有的 JsonNode 根节点，使读接口立即看到写后的状态（同一进程内读写一致）。
 * 生产按 C19 替换为 MyBatis-Plus 仓储（含事务），本类替换不影响 application / interfaces。</p>
 *
 * <p>本体零改动：这里只承载本体 V3.0 已有属性的状态变更，不新增概念 / 字段。</p>
 */
package com.ontology.admin.runtime.command;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Map;

@Repository
public class DemoCommandRepository {

    private final ObjectMapper mapper;
    /** 可变根：与查询仓储加载的同一份 JSON 的独立可变副本 */
    private final ObjectNode root;

    public DemoCommandRepository(ObjectMapper mapper) throws IOException {
        this.mapper = mapper;
        try (InputStream in = getClass().getResourceAsStream("/demo-data.json")) {
            if (in == null) throw new IOException("demo-data.json not found in classpath");
            this.root = (ObjectNode) mapper.readTree(in);
        }
    }

    /** 返回指定集合的可变数组节点（不存在则创建） */
    public ArrayNode array(String key) {
        JsonNode node = root.get(key);
        if (node == null || !node.isArray()) {
            ArrayNode created = mapper.createArrayNode();
            root.set(key, created);
            return created;
        }
        return (ArrayNode) node;
    }

    /** 按 id 字段在集合中定位对象节点；找不到返回 null */
    public ObjectNode find(String collection, String idField, String id) {
        for (JsonNode n : array(collection)) {
            if (n.isObject() && id.equals(n.path(idField).asText())) return (ObjectNode) n;
        }
        return null;
    }

    /** 追加一条操作日志（A8 append-only）：只 add，不提供 update/delete */
    public void appendOperationLog(ObjectNode log) {
        array("operationLogs").add(log);
    }

    public ObjectMapper mapper() { return mapper; }

    /** 供查询仓储共享根节点引用：使写后的状态对只读投影立即可见 */
    public ObjectNode sharedRoot() { return root; }
}
