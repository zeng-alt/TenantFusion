@ApplicationModule(
        allowedDependencies = {
                "domain :: command", "domain :: handler", "domain :: entity", "domain :: repository",
                "domain :: query", "domain :: event", "domain :: security", "infrastructure :: entity",
                "infrastructure :: repository", "infrastructure :: security", "infrastructure :: tenantstore",
                "query :: api", "query :: dto"
        }
)
package com.github.zeng.alt.admin.query.service;

import org.springframework.modulith.ApplicationModule;
