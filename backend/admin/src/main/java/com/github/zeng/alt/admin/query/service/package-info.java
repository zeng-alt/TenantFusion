@ApplicationModule(
        allowedDependencies = {
                "domain :: command", "domain :: model", "domain :: port", "infrastructure :: entity",
                "infrastructure :: repository", "infrastructure :: security", "infrastructure :: tenantstore",
                "query :: api", "query :: dto"
        }
)
package com.github.zeng.alt.admin.query.service;

import org.springframework.modulith.ApplicationModule;
