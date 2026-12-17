@ApplicationModule(
        allowedDependencies = {
                "domain :: command", "domain :: aggregate", "domain :: entity", "domain :: value", "domain :: repository",
                "domain :: query", "domain :: security", "domain :: event"
        }
)
package com.github.zeng.alt.admin.infrastructure;

import org.springframework.modulith.ApplicationModule;
