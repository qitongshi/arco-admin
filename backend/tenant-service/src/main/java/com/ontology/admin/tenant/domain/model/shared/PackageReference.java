package com.ontology.admin.tenant.domain.model.shared;

import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;

/**
 * PackageReference —— 外部套餐配置的引用快照（建模文档 §2：Package 非聚合）。
 * Tenant 只持 packageId；名称与配额经 ACL 端口按需拉取，不落进 Tenant 聚合。
 */
public final class PackageReference implements ValueObject {

    private final PackageId packageId;
    private final String packageName;
    private final CapabilityQuota capabilityQuota;

    public PackageReference(PackageId packageId, String packageName,
                            CapabilityQuota capabilityQuota) {
        this.packageId = Objects.requireNonNull(packageId);
        this.packageName = Objects.requireNonNull(packageName);
        this.capabilityQuota = Objects.requireNonNull(capabilityQuota);
    }

    public PackageId packageId() { return packageId; }
    public String packageName() { return packageName; }
    public CapabilityQuota capabilityQuota() { return capabilityQuota; }

    @Override
    public boolean equals(Object o) {
        return o instanceof PackageReference p
                && packageId.equals(p.packageId)
                && packageName.equals(p.packageName)
                && capabilityQuota.equals(p.capabilityQuota);
    }

    @Override
    public int hashCode() {
        return Objects.hash(packageId, packageName, capabilityQuota);
    }
}
