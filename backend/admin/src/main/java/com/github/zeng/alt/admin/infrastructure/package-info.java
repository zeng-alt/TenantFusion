@ApplicationModule(
        allowedDependencies = {"domain :: port", "domain :: model", "domain :: command"}
)
package com.github.zeng.alt.admin.infrastructure;

import org.springframework.modulith.ApplicationModule;
