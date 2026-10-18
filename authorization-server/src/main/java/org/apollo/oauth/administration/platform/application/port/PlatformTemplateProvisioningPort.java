package org.apollo.oauth.administration.platform.application.port;

import java.util.List;
import org.apollo.oauth.administration.platform.application.model.TemplateProvisioningCommand;
import org.apollo.oauth.administration.platform.application.model.TemplateFieldProvisioningCommand;

/** 在调用方租户事务内写入默认模板。 */
public interface PlatformTemplateProvisioningPort {
    void provision(List<TemplateProvisioningCommand> templates,
                   List<TemplateFieldProvisioningCommand> fields);
}
