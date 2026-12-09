/**
 * 演示数据播种：把 demo-data.json 中的身份 / 用户 / 权限 / 履职关系装入领域仓储。
 *
 * <p>仅在 runtime 适配层执行；口令以领域哈希端口生成，原文不写入任何演示数据文件、
 * DTO 或日志。生产环境由数据库初始化与身份管理流程替代本类。</p>
 */
package com.ontology.admin.runtime.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ontology.admin.auth.bootstrap.AdapterWiring;
import com.ontology.admin.auth.domain.model.identity.Credential;
import com.ontology.admin.auth.domain.model.identity.Email;
import com.ontology.admin.auth.domain.model.identity.IdentityStatus;
import com.ontology.admin.auth.domain.model.identity.Mobile;
import com.ontology.admin.auth.domain.model.identity.UserIdentity;
import com.ontology.admin.auth.domain.model.member.MemberStatus;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.OrgId;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.runtime.command.DemoCommandRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class DemoAuthSeeder implements ApplicationRunner {

    /** 演示口令；所有预置账号共用，仅用于本地 / demo 环境 */
    public static final String DEMO_PASSWORD = "Admin@123456";

    private final AdapterWiring wiring;
    private final DemoCommandRepository commands;

    public DemoAuthSeeder(AdapterWiring wiring, DemoCommandRepository commands) {
        this.wiring = wiring;
        this.commands = commands;
    }

    @Override
    public void run(ApplicationArguments args) {
        ObjectNode root = commands.sharedRoot();
        seedIdentities(root);
        seedUsers(root);
        seedGrants(root);
        seedFeatureFlags(root);
    }

    /** CFG-01：从系统配置初始化三员管理开关，默认关闭 */
    private void seedFeatureFlags(ObjectNode root) {
        JsonNode configs = root.get("systemConfigs");
        if (configs == null || !configs.isArray()) return;
        for (JsonNode n : configs) {
            if ("security.threeAdminsEnabled".equals(text(n, "configKey"))) {
                wiring.setThreeAdminsEnabled(Boolean.parseBoolean(text(n, "configValue", "false")));
            }
        }
    }

    private void seedIdentities(ObjectNode root) {
        JsonNode items = root.get("identities");
        if (items == null || !items.isArray()) return;
        for (JsonNode n : items) {
            String emailText = text(n, "email");
            String mobileText = text(n, "mobile");
            Email email = emailText == null ? null : new Email(emailText);
            Mobile mobile = mobileText == null ? null : new Mobile(mobileText);
            Credential credential = new Credential(wiring.hasher.hash(DEMO_PASSWORD));
            IdentityStatus status = IdentityStatus.valueOf(text(n, "identityStatus", "ACTIVE"));

            wiring.identityRepo.save(UserIdentity.restore(
                    new IdentityId(text(n, "identityId")),
                    email, mobile, credential, status,
                    n.path("realNameVerified").asBoolean(false), 0));
        }
    }

    private void seedUsers(ObjectNode root) {
        JsonNode items = root.get("users");
        if (items == null || !items.isArray()) return;
        for (JsonNode n : items) {
            wiring.userRepo.save(User.restore(
                    new UserId(text(n, "userId")),
                    new IdentityId(text(n, "identityId")),
                    text(n, "username"), text(n, "nickname"),
                    new OrgId(text(n, "orgId", OrgId.root().value())),
                    MemberStatus.valueOf(text(n, "status", "ACTIVE")),
                    null, 0));
        }
    }

    private void seedGrants(ObjectNode root) {
        JsonNode sessions = root.get("demoSessions");
        if (sessions == null) return;
        for (String dutyName : List.of("SYS_ADMIN", "SEC_ADMIN", "AUDIT_ADMIN")) {
            JsonNode s = sessions.get(dutyName);
            if (s == null) continue;
            wiring.seedDuty(text(s, "identityId"), AdminDutyType.valueOf(dutyName));

            Set<String> keys = new HashSet<>();
            s.path("permKeys").forEach(k -> keys.add(k.asText()));
            wiring.seedPermissions(text(s, "userId"), keys);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static String text(JsonNode node, String field, String fallback) {
        String value = text(node, field);
        return value == null || value.isBlank() ? fallback : value;
    }
}
