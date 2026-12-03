import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.file.domain.event.FileEvents;
import com.ontology.admin.file.domain.model.FileResource;
import com.ontology.admin.file.domain.model.shared.FileId;
import com.ontology.admin.file.domain.model.shared.FileSize;
import com.ontology.admin.file.domain.model.shared.MimeType;
import com.ontology.admin.file.domain.model.shared.StorageKey;
import com.ontology.admin.file.domain.repository.FileRepositories;
import com.ontology.admin.file.domain.service.FileSizeLimitSpec;
import com.ontology.admin.file.domain.service.FileTypeWhitelistSpec;
import com.ontology.admin.file.domain.service.Ports;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * file-service domain 层冒烟测试（纯 main，不依赖 JUnit / Spring）。
 *
 * 覆盖：A12（只存元数据、类型白名单、大小上限、逻辑删除）/ A22（V2.6 写幂等与前置校验不跳过）/
 * **A23 款 1（V2.7 `fileSize > 0`，0 字节空文件非法）**、
 * 建模 §6 聚合与事件契约，以及【裁决 A 复用】两处运维留白的策略注入与「零硬编码」禁令。
 *
 * 【测试里的假策略不是 domain 硬编码】下方 lambda / Set.of 全部位于测试源，
 * 用于证明「换策略即换行为」；验证阶段对 src/main/java 单独扫描白名单残留。
 */
public final class FileDomainSmokeTest {

    private static int passed = 0;
    private static final Instant NOW = Instant.parse("2026-11-29T09:00:00Z");

    private static final String OBJECT_KEY = "2026/11/a.png";

    public static void main(String[] args) {
        testValueObjects();
        testPolicyInjectionAdjudicationA();
        testValidationOrder();
        testA12TypeAndSize();
        testAggregateCreate();
        testMarkDeleted();
        testEvents();
        testNoHardcodedBusinessRules();
        testRepositoryContract();
        testC08CallContext();

        System.out.println("FileDomainSmokeTest: " + passed + " 项断言全部通过");
    }

    // ---------- 值对象 ----------

    private static void testValueObjects() {
        check("FileId 取值", "F1".equals(new FileId("F1").value()));
        check("FileId 按值相等", new FileId("F1").equals(new FileId("F1")));
        check("FileId 不同值不等", !new FileId("F1").equals(new FileId("F2")));
        check("FileId 与普通字符串不等", !new FileId("F1").equals("F1"));
        check("FileId 与 null 不等", !new FileId("F1").equals(null));
        expectViolation("FileId 空白拒绝", "", () -> new FileId(" "));
        expectViolation("FileId null 拒绝", "", () -> new FileId(null));

        MimeType png = new MimeType("image/png");
        check("MimeType 取值", "image/png".equals(png.value()));
        check("MimeType 按值相等", png.equals(new MimeType("image/png")));
        check("MimeType hashCode 一致", png.hashCode() == new MimeType("image/png").hashCode());
        check("MimeType toString", "image/png".equals(png.toString()));
        check("MimeType 不同值不等", !png.equals(new MimeType("application/pdf")));
        check("MimeType 允许任意非空格式（不做白名单）",
                "x-custom/thing".equals(new MimeType("x-custom/thing").value()));
        expectViolation("MimeType 空串拒绝(A12)", "A12", () -> new MimeType(""));
        expectViolation("MimeType 空白拒绝(A12)", "A12", () -> new MimeType("   "));
        expectViolation("MimeType 含空格拒绝(A12)", "A12", () -> new MimeType("image /png"));
        expectViolation("MimeType 含制表符拒绝(A12)", "A12", () -> new MimeType("image\t/png"));
        expectViolation("MimeType null 拒绝", "", () -> new MimeType(null));
        check("MimeType 字段全 final", allFieldsFinal(MimeType.class));

        FileSize s512 = new FileSize(512L);
        check("FileSize 取值", 512L == s512.bytes());
        check("FileSize 按值相等", s512.equals(new FileSize(512L)));
        check("FileSize hashCode 一致", s512.hashCode() == new FileSize(512L).hashCode());
        check("FileSize toString", "512".equals(s512.toString()));
        expectViolation("A23 款1：0 字节空文件拒绝(A12)", "A12", () -> new FileSize(0L));
        check("A23 款1：1 字节为最小合法值", 1L == new FileSize(1L).bytes());
        check("A23 款1：Long.MAX_VALUE 可建",
                Long.MAX_VALUE == new FileSize(Long.MAX_VALUE).bytes());
        expectViolation("A23 款1：负值拒绝(A12)", "A12", () -> new FileSize(-1L));
        expectViolation("A23 款1：更小负值拒绝(A12)", "A12", () -> new FileSize(-99L));
        check("FileSize 字段全 final", allFieldsFinal(FileSize.class));

        StorageKey key = new StorageKey("bucket-1", OBJECT_KEY);
        check("StorageKey.bucket", "bucket-1".equals(key.bucket()));
        check("StorageKey.objectKey", OBJECT_KEY.equals(key.objectKey()));
        check("StorageKey 按值相等", key.equals(new StorageKey("bucket-1", OBJECT_KEY)));
        check("StorageKey hashCode 一致",
                key.hashCode() == new StorageKey("bucket-1", OBJECT_KEY).hashCode());
        check("StorageKey toString", "bucket-1:2026/11/a.png".equals(key.toString()));
        check("StorageKey bucket 不同则不等",
                !key.equals(new StorageKey("bucket-2", OBJECT_KEY)));
        expectViolation("StorageKey 前导 / 拒绝(A12)", "A12",
                () -> new StorageKey("bucket-1", "/a.png"));
        expectViolation("StorageKey 路径穿越 .. 拒绝(A12)", "A12",
                () -> new StorageKey("bucket-1", "a/../secret.png"));
        expectViolation("StorageKey 空白 bucket 拒绝(A12)", "A12",
                () -> new StorageKey(" ", OBJECT_KEY));
        expectViolation("StorageKey 空 objectKey 拒绝(A12)", "A12",
                () -> new StorageKey("bucket-1", ""));
        expectViolation("StorageKey objectKey 含空格拒绝(A12)", "A12",
                () -> new StorageKey("bucket-1", "a b.png"));
        expectViolation("StorageKey null bucket 拒绝", "",
                () -> new StorageKey(null, OBJECT_KEY));
        expectViolation("StorageKey null objectKey 拒绝", "",
                () -> new StorageKey("bucket-1", null));
        check("StorageKey 字段全 final", allFieldsFinal(StorageKey.class));
    }

    // ---------- 裁决 A：两处运维留白的策略注入 ----------

    private static void testPolicyInjectionAdjudicationA() {
        FileTypeWhitelistSpec open = types("image/png", "application/pdf");
        check("裁决A①：白名单内类型满足", open.isSatisfiedBy(new MimeType("image/png")));
        check("裁决A①：白名单外类型不满足", !open.isSatisfiedBy(new MimeType("text/html")));
        check("裁决A①：null 不满足", !open.isSatisfiedBy(null));
        check("裁决A①：白名单内断言放行",
                safe(() -> open.assertAllowed(new MimeType("application/pdf"))));
        expectViolation("裁决A①：白名单外断言拒绝(A12)", "A12",
                () -> open.assertAllowed(new MimeType("text/html")));

        // 换策略 → domain 行为随之改变，证明没有硬编码白名单
        FileTypeWhitelistSpec pdfOnly = types("application/pdf");
        check("裁决A①：换策略后 png 不满足", !pdfOnly.isSatisfiedBy(new MimeType("image/png")));
        check("裁决A①：换策略后 pdf 满足", pdfOnly.isSatisfiedBy(new MimeType("application/pdf")));
        FileTypeWhitelistSpec none = types();
        check("裁决A①：空策略全拒绝", !none.isSatisfiedBy(new MimeType("image/png")));

        // ② 配额：换上限即换行为
        FileSizeLimitSpec q1024 = quota(1024L);
        check("裁决A②：512 在 1024 上限内", q1024.isWithinLimit(new FileSize(512L), "avatar"));
        check("裁决A②：1024 边界通过", q1024.isWithinLimit(new FileSize(1024L), "avatar"));
        check("裁决A②：1025 超上限", !q1024.isWithinLimit(new FileSize(1025L), "avatar"));
        check("裁决A②：limitOf 暴露当前生效上限", 1024L == q1024.limitOf("avatar"));
        FileSizeLimitSpec q256 = quota(256L);
        check("裁决A②：换策略后 512 被拒", !q256.isWithinLimit(new FileSize(512L), "avatar"));
        check("裁决A②：换策略后 256 通过", q256.isWithinLimit(new FileSize(256L), "avatar"));

        // 配额按业务模块变化：对应建模「配额来自套餐快照」形状
        Ports.FileQuotaPort perModule = b -> "avatar".equals(b) ? 800L : 100L;
        FileSizeLimitSpec snapshot = new FileSizeLimitSpec(perModule);
        check("裁决A②：avatar 得 800", 800L == snapshot.limitOf("avatar"));
        check("裁决A②：contract 得 100", 100L == snapshot.limitOf("contract"));
        check("裁决A②：快照形状下 700 通过", snapshot.isWithinLimit(new FileSize(700L), "avatar"));
        check("裁决A②：快照形状下 801 被拒", !snapshot.isWithinLimit(new FileSize(801L), "avatar"));

        // 两处策略共同作用于聚合创建
        expectViolation("裁决A：白名单外上传被拒(A12)", "A12",
                () -> create(OBJECT_KEY, "text/html", 512L, open, q1024));
        expectViolation("裁决A：超限上传被拒(A12)", "A12",
                () -> create(OBJECT_KEY, "image/png", 2048L, open, q1024));
        check("裁决A：换整套策略后原本被拒的类型可上传", safe(() ->
                create(OBJECT_KEY, "text/html", 512L, types("text/html"), q1024)));
        check("裁决A：换整套策略后原本被拒的大小可上传", safe(() ->
                create(OBJECT_KEY, "image/png", 2048L, open, quota(4096L))));
    }

    // ---------- 校验顺序 ----------

    private static void testValidationOrder() {
        // 类型白名单优先于大小上限
        expectViolation("校验顺序：类型优先于大小(A12)", "A12",
                () -> create(OBJECT_KEY, "text/html", 99999L, types("image/png"), quota(1L)));
        check("校验顺序：类型通过后大小仍生效", safe(() ->
                create(OBJECT_KEY, "image/png", 1L, types("image/png"), quota(1L))));
    }

    // ---------- A12 类型与大小 ----------

    private static void testA12TypeAndSize() {
        FileSizeLimitSpec q1024 = quota(1024L);
        check("A12：1 字节在 1024 上限内", q1024.isWithinLimit(new FileSize(1L), "avatar"));
        check("A12：null size 不通过", !q1024.isWithinLimit(null, "avatar"));
        expectViolation("A12：null size 断言拒绝", "A12",
                () -> q1024.assertWithinLimit(null, "avatar"));
        expectViolation("A12：超限断言拒绝", "A12",
                () -> q1024.assertWithinLimit(new FileSize(1025L), "avatar"));
        check("A12：边界 1024 断言放行",
                safe(() -> q1024.assertWithinLimit(new FileSize(1024L), "avatar")));

        // A23 款1：0 字节在值对象构造期即被拒，聚合 create 不会拿到非法 FileSize
        expectViolation("A23 款1：create 传 0 字节在值对象构造期拒绝(A12)", "A12",
                () -> create(OBJECT_KEY, "image/png", 0L, types("image/png"), q1024));
        check("A23 款1：C15 上界策略与 A23 下界正交（1 字节仍受配额约束）",
                !quota(0L).isWithinLimit(new FileSize(1L), "avatar"));

        // 负配额 = 策略配置错误，fail-closed 一律拒绝
        FileSizeLimitSpec broken = quota(-1L);
        check("A12：负配额时 1 字节也被拒（fail-closed）",
                !broken.isWithinLimit(new FileSize(1L), "avatar"));
        expectViolation("A12：负配额断言拒绝", "A12",
                () -> broken.assertWithinLimit(new FileSize(1L), "avatar"));

        expectViolation("规约构造：null 端口拒绝", "",
                () -> new FileSizeLimitSpec(null));
        expectViolation("规约构造：null 类型策略拒绝", "",
                () -> new FileTypeWhitelistSpec(null));

        // 值对象自身的 A12 校验先于 create（参数构造期）
        expectViolation("聚合 create：fileName 空白拒绝(A12)", "A12",
                () -> FileResource.create(new FileId("F1"), " ",
                        new StorageKey("b", OBJECT_KEY), new MimeType("image/png"),
                        new FileSize(1L), "avatar", "u1", CallContext.forSystemOperation(),
                        types("image/png"), q1024, NOW));
        expectViolation("聚合 create：bizModule 空白拒绝(A12)", "A12",
                () -> FileResource.create(new FileId("F1"), "a.png",
                        new StorageKey("b", OBJECT_KEY), new MimeType("image/png"),
                        new FileSize(1L), " ", "u1", CallContext.forSystemOperation(),
                        types("image/png"), q1024, NOW));
        expectViolation("聚合 create：uploadedBy 空白拒绝(A12)", "A12",
                () -> FileResource.create(new FileId("F1"), "a.png",
                        new StorageKey("b", OBJECT_KEY), new MimeType("image/png"),
                        new FileSize(1L), "avatar", " ", CallContext.forSystemOperation(),
                        types("image/png"), q1024, NOW));
    }

    // ---------- 聚合创建 / 重建 ----------

    private static void testAggregateCreate() {
        FileResource f = okCreate();
        check("聚合：本体属性同源", "a.png".equals(f.fileName())
                && "bucket-1".equals(f.storageKey().bucket())
                && OBJECT_KEY.equals(f.storageKey().objectKey())
                && "image/png".equals(f.mimeType().value())
                && 512L == f.fileSize().bytes()
                && "avatar".equals(f.bizModule())
                && "u1".equals(f.uploadedBy()));
        check("聚合：id 为 FileId", "F1".equals(f.id().value()));
        check("聚合：初始未删除", !f.isDeleted());
        check("聚合：registerEvent 使 version=1", 1L == f.version());
        check("聚合：peek 不移除事件", f.peekDomainEvents().size() == 1);
        check("聚合：pull 取出 1 条", f.pullDomainEvents().size() == 1);
        check("聚合：pull 后清空", f.pullDomainEvents().isEmpty());
        check("聚合：pull 返回不可变快照", isUnmodifiableList(f.peekDomainEvents()));

        // restore 不是业务事实
        FileResource restored = FileResource.restore(
                new FileId("F2"), "b.png", new StorageKey("b", OBJECT_KEY),
                new MimeType("application/pdf"), new FileSize(10L), "contract", "u2",
                true, 7L);
        check("restore：version 回填", 7L == restored.version());
        check("restore：deleted 保持", restored.isDeleted());
        check("restore：属性完整", "b.png".equals(restored.fileName())
                && "contract".equals(restored.bizModule()));
        check("restore：不发事件", restored.pullDomainEvents().isEmpty());
        check("restore：已删除聚合再次 markDeleted 幂等", safe(() ->
                restored.markDeleted(CallContext.forSystemOperation(), NOW)));
        check("restore：幂等删除仍不发事件", restored.pullDomainEvents().isEmpty());
        check("restore：幂等删除不改 version", 7L == restored.version());
    }

    // ---------- A12 逻辑删除 ----------

    private static void testMarkDeleted() {
        FileResource f = okCreate();
        f.pullDomainEvents();                       // 清掉上传事件

        f.markDeleted(CallContext.forSystemOperation(), NOW);
        check("删除：isDeleted 置位", f.isDeleted());
        check("删除：version 递增至 2", 2L == f.version());
        java.util.List<DomainEvent> events = f.pullDomainEvents();
        check("删除：发出 1 条事件", events.size() == 1);
        check("删除：事件类型 FileDeleted", events.get(0) instanceof FileEvents.FileDeleted);
        FileEvents.FileDeleted deleted = (FileEvents.FileDeleted) events.get(0);
        check("删除：事件带 bucket", "bucket-1".equals(deleted.bucket()));
        check("删除：事件带 objectKey", OBJECT_KEY.equals(deleted.objectKey()));
        check("删除：事件 fileId", "F1".equals(deleted.fileId()));

        // A22 / V2.6：重复删除是「值未变」的幂等写命令，不发事件、不改 version
        f.markDeleted(CallContext.forSystemOperation(), NOW);
        check("删除：重复调用仍 isDeleted", f.isDeleted());
        check("删除：重复调用不发事件", f.pullDomainEvents().isEmpty());
        check("删除：重复调用不改 version", 2L == f.version());

        // A22 明文：幂等分支也不得跳过前置校验（CallContext 不可为 null）
        expectViolation("A22：已删除后 null 上下文仍在参数校验前拒绝", "",
                () -> f.markDeleted(null, NOW));
        check("A22：null 上下文拒绝不发事件", f.pullDomainEvents().isEmpty());
        check("A22：null 上下文拒绝不改 version", 2L == f.version());

        // 前置校验在删除路径同样生效，且拒绝时状态不变
        FileResource g = okCreate();
        g.pullDomainEvents();
        expectViolation("删除：null 上下文拒绝", "",
                () -> g.markDeleted(null, NOW));
        check("删除：拒绝后未置位", !g.isDeleted());
        check("删除：拒绝路径不发事件", g.pullDomainEvents().isEmpty());
        check("删除：拒绝路径不改 version", 1L == g.version());
    }

    // ---------- 事件契约 ----------

    private static void testEvents() {
        FileResource f = okCreate();
        DomainEvent uploaded = f.pullDomainEvents().get(0);
        check("事件：上传类型为 FileUploaded", uploaded instanceof FileEvents.FileUploaded);
        check("事件：eventType", "FileUploaded".equals(uploaded.eventType()));
        check("事件：aggregateType", "FileResource".equals(uploaded.aggregateType()));
        check("事件：aggregateId", "F1".equals(uploaded.aggregateId()));
        check("事件：identityId 恒空（本体无操作人属性）", "".equals(uploaded.identityId()));
        check("事件：occurredAt", NOW.equals(uploaded.occurredAt()));
        Map<String, Object> up = uploaded.payload();
        check("事件：上传载荷恰好 6 个键", up.size() == 6);
        check("事件：载荷含 fileName/mimeType/fileSize/bizModule/uploadedBy",
                "a.png".equals(up.get("fileName"))
                        && "image/png".equals(up.get("mimeType"))
                        && Long.valueOf(512L).equals(up.get("fileSize"))
                        && "avatar".equals(up.get("bizModule"))
                        && "u1".equals(up.get("uploadedBy")));
        check("事件：载荷不含二进制内容",
                !up.containsKey("content") && !up.containsKey("bytes") && !up.containsKey("binary"));
        check("事件：载荷不含 storageKey（上传不需清理）", !up.containsKey("storageKey"));
        check("事件：载荷不可变", isUnmodifiableMap(up));

        f.markDeleted(CallContext.forSystemOperation(), NOW);
        DomainEvent del = f.pullDomainEvents().get(0);
        check("事件：删除 eventType", "FileDeleted".equals(del.eventType()));
        check("事件：删除 aggregateId", "F1".equals(del.aggregateId()));
        check("事件：删除 identityId 空", "".equals(del.identityId()));
        Map<String, Object> dp = del.payload();
        check("事件：删除载荷恰好 3 个键", dp.size() == 3);
        check("事件：删除载荷含 storageKey 两段（物理清理必需）",
                "bucket-1".equals(dp.get("bucket")) && OBJECT_KEY.equals(dp.get("objectKey")));
        check("事件：删除载荷不含二进制 / 配置值",
                !dp.containsKey("content") && !dp.containsKey("configValue"));
        check("事件：删除载荷不可变", isUnmodifiableMap(dp));
        check("事件：两个事件类字段全 final",
                allFieldsFinal(FileEvents.FileUploaded.class)
                        && allFieldsFinal(FileEvents.FileDeleted.class));
    }

    // ---------- 裁决 A 禁令：零硬编码、零臆造能力 ----------

    private static void testNoHardcodedBusinessRules() {
        // 聚合字段：6 个本体属性（fileId 在基类）+ 1 个 deleted 标记，精确 7 个
        Set<String> fields = fieldNames(FileResource.class);
        check("禁令：聚合声明字段恰好 7 个", fields.size() == 7);
        check("禁令：字段名与本体属性逐字同源",
                fields.equals(Set.of("fileName", "storageKey", "mimeType",
                        "fileSize", "bizModule", "uploadedBy", "deleted")));
        check("禁令：无 status / effectiveStatus / configValue 等臆造字段",
                !fields.contains("status") && !fields.contains("effectiveStatus")
                        && !fields.contains("configValue"));
        check("禁令：聚合无集合 / Map 字段（无硬编码白名单）",
                !hasCollectionField(FileResource.class));
        check("禁令：值对象无集合 / Map 字段",
                !hasCollectionField(MimeType.class) && !hasCollectionField(FileSize.class)
                        && !hasCollectionField(StorageKey.class));
        check("禁令：2 规约均无集合 / Map 字段（策略必然外置）",
                !hasCollectionField(FileTypeWhitelistSpec.class)
                        && !hasCollectionField(FileSizeLimitSpec.class));
        check("禁令：事件类无集合 / Map 字段",
                !hasCollectionField(FileEvents.FileUploaded.class)
                        && !hasCollectionField(FileEvents.FileDeleted.class));
        check("禁令：MimeType 无静态白名单常量",
                !hasStaticCollectionOrMap(MimeType.class));
        check("禁令：FileSize 无静态上限常量",
                !hasStaticField(FileSize.class));
        check("禁令：StorageKey 无静态前缀模板常量",
                !hasStaticField(StorageKey.class));

        // 不臆造本体未定义的业务能力
        String[] forbidden = {"changeName", "changeStorageKey", "changeMimeType",
                "delete", "purge", "enable", "disable", "restoreDeleted", "setDeleted",
                "markUploaded", "upload", "setStatus"};
        for (String m : forbidden) {
            check("禁令：聚合不存在臆造方法 " + m, !hasMethod(FileResource.class, m));
        }
        check("禁令：规约类无硬编码判定方法 isPng / isPdf",
                !hasMethod(FileTypeWhitelistSpec.class, "isPng")
                        && !hasMethod(FileTypeWhitelistSpec.class, "isPdf"));

        // 2 个策略端口齐备
        check("禁令：Ports 恰好 2 个策略接口", Ports.class.getDeclaredClasses().length == 2);
        check("禁令：FileTypePolicyPort 存在", hasNested(Ports.class, "FileTypePolicyPort"));
        check("禁令：FileQuotaPort 存在", hasNested(Ports.class, "FileQuotaPort"));
    }

    // ---------- 仓储契约 ----------

    private static void testRepositoryContract() {
        Class<?> repo = FileRepositories.FileResourceRepository.class;
        check("仓储：继承 Repository", Repository.class.isAssignableFrom(repo));
        check("仓储：仅声明 1 个自有方法（findById / save 由基类提供）",
                repo.getDeclaredMethods().length == 1);
        check("仓储：自有方法为 findByBiz", hasMethod(repo, "findByBiz"));
        check("仓储：无物理 delete / remove / purge 契约",
                !hasMethod(repo, "delete") && !hasMethod(repo, "remove")
                        && !hasMethod(repo, "purge") && !hasMethod(repo, "deleteById"));
        check("仓储：无恢复方法", !hasMethod(repo, "restoreDeleted"));
    }

    // ---------- C08：统一调用上下文协议（方案 A + 子决策 1 A） ----------

    private static void testC08CallContext() {
        // ① 两个 domain 入口统一接收 CallContext（唯一注入通道）
        check("C08：FileResource.create 第 8 参为 CallContext",
                paramType(FileResource.class, "create", 11, 7) == CallContext.class);
        check("C08：markDeleted 第 1 参为 CallContext",
                paramType(FileResource.class, "markDeleted", 2, 0) == CallContext.class);

        // ② 两个入口都拒绝 null CallContext
        expectViolation("C08：create 的 CallContext 为 null 拒绝", "", () -> FileResource.create(
                new FileId("F-N1"), "a.png", new StorageKey("bucket-1", OBJECT_KEY),
                new MimeType("image/png"), new FileSize(1L), "avatar", "u1", null,
                types("image/png"), quota(1024L), NOW));
        FileResource f = okCreate();
        f.pullDomainEvents();
        expectViolation("C08：markDeleted 的 CallContext 为 null 拒绝", "", () ->
                f.markDeleted(null, NOW));
        check("C08：null 上下文拒绝后聚合状态不变", !f.isDeleted() && 1L == f.version());

        // ③ 无会话态上下文可显式构造
        CallContext sys = CallContext.forSystemOperation();
        FileResource sysFile = FileResource.create(
                new FileId("F-SYS"), "a.png", new StorageKey("bucket-1", OBJECT_KEY),
                new MimeType("image/png"), new FileSize(1L), "avatar", "u1", sys,
                types("image/png"), quota(1024L), NOW);
        DomainEvent ev = sysFile.pullDomainEvents().get(0);
        check("C08：系统态上传事件 identityId 恒空串", "".equals(ev.identityId()));
        check("C08：系统态上下文可显式构造且为系统触发", sys.isSystemTriggered());

        // ④ 带完整身份字段的上下文不改变事件契约
        CallContext rich = CallContext.of("id-9", "u-9", "bob", "SYS_ADMIN");
        FileResource richFile = FileResource.create(
                new FileId("F-RICH"), "a.png", new StorageKey("bucket-1", OBJECT_KEY),
                new MimeType("image/png"), new FileSize(1L), "avatar", "u1", rich,
                types("image/png"), quota(1024L), NOW);
        check("C08：带完整身份上下文不改事件 identityId 恒空串",
                "".equals(richFile.pullDomainEvents().get(0).identityId()));
    }

    /** 反射取指定 arity 方法的第 index 个参数类型，钉死 C08 的签名形状 */
    private static Class<?> paramType(Class<?> type, String method, int arity, int index) {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().equals(method) && m.getParameterCount() == arity) {
                return m.getParameterTypes()[index];
            }
        }
        return null;
    }

    // ---------- 测试基建 ----------

    private static FileTypeWhitelistSpec types(String... allowed) {
        Set<String> set = Set.of(allowed);
        return new FileTypeWhitelistSpec(m -> set.contains(m.value()));
    }

    private static FileSizeLimitSpec quota(long max) {
        return new FileSizeLimitSpec(b -> max);
    }

    private static FileResource create(String objectKey, String mime, long size,
                                       FileTypeWhitelistSpec typeSpec,
                                       FileSizeLimitSpec sizeSpec) {
        return FileResource.create(
                new FileId("F1"), "a.png", new StorageKey("bucket-1", objectKey),
                new MimeType(mime), new FileSize(size), "avatar", "u1",
                CallContext.forSystemOperation(), typeSpec, sizeSpec, NOW);
    }

    private static FileResource okCreate() {
        return create(OBJECT_KEY, "image/png", 512L, types("image/png"), quota(1024L));
    }

    private static Set<String> fieldNames(Class<?> type) {
        Set<String> names = new HashSet<>();
        for (Field f : type.getDeclaredFields()) {
            names.add(f.getName());
        }
        return names;
    }

    private static boolean allFieldsFinal(Class<?> type) {
        for (Field f : type.getDeclaredFields()) {
            if (!Modifier.isFinal(f.getModifiers())) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasCollectionField(Class<?> type) {
        for (Field f : type.getDeclaredFields()) {
            if (Collection.class.isAssignableFrom(f.getType())
                    || Map.class.isAssignableFrom(f.getType())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasStaticCollectionOrMap(Class<?> type) {
        for (Field f : type.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())
                    && (Collection.class.isAssignableFrom(f.getType())
                    || Map.class.isAssignableFrom(f.getType()))) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasStaticField(Class<?> type) {
        for (Field f : type.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasMethod(Class<?> type, String name) {
        for (Method m : type.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasNested(Class<?> type, String simpleName) {
        for (Class<?> c : type.getDeclaredClasses()) {
            if (c.getSimpleName().equals(simpleName)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isUnmodifiableList(java.util.List<?> list) {
        try {
            list.add(null);
            return false;
        } catch (UnsupportedOperationException e) {
            return true;
        }
    }

    private static boolean isUnmodifiableMap(Map<String, Object> map) {
        try {
            map.put("x", "y");
            return false;
        } catch (UnsupportedOperationException e) {
            return true;
        }
    }

    private static void check(String name, boolean condition) {
        if (!condition) {
            throw new AssertionError("断言失败: " + name);
        }
        passed++;
    }

    private static boolean safe(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void expectViolation(String name, String axiom, Runnable action) {
        try {
            action.run();
            throw new AssertionError("期望违反 " + axiom + " 但通过: " + name);
        } catch (DomainRuleViolation e) {
            check(name + " → " + axiom, axiom.isEmpty() || axiom.equals(e.axiom()));
        } catch (NullPointerException e) {
            check(name + " → 参数校验", axiom.isEmpty());
        } catch (IllegalArgumentException e) {
            check(name + " → 参数校验", axiom.isEmpty());
        }
    }
}
