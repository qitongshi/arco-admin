package com.ontology.admin.auth.application;

import com.ontology.admin.auth.application.usecase.AssertSessionValidUseCase;
import com.ontology.admin.auth.application.usecase.DisableIdentityUseCase;
import com.ontology.admin.auth.application.usecase.InviteMemberUseCase;
import com.ontology.admin.auth.application.usecase.LoginUseCase;
import com.ontology.admin.auth.application.usecase.LogoutUseCase;
import com.ontology.admin.auth.application.usecase.SwitchDutyUseCase;
import com.ontology.admin.auth.application.usecase.SwitchTenantUseCase;

/** 应用服务集合，供 interfaces 层一次性注入（等价于 Step 4 的 @Component 注入） */
public record UseCases(
        LoginUseCase login,
        InviteMemberUseCase inviteMember,
        SwitchTenantUseCase switchTenant,
        SwitchDutyUseCase switchDuty,
        AssertSessionValidUseCase assertSession,
        DisableIdentityUseCase disableIdentity,
        LogoutUseCase logout
) {}
