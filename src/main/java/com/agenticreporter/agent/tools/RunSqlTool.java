package com.agenticreporter.agent.tools;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolInput;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.sql.ViewCatalog;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.TreeSet;

/** Free questions: one SELECT that the model writes itself. Exists only while the switch is on. */
@Component
class RunSqlTool implements AgentTools {

    record Input(@ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
                 @ToolParam(description = "One SELECT") String sql) implements ToolInput {
    }

    private final List<ToolCallback> tools;

    RunSqlTool(ToolFactory factory, FreeQueries queries, ViewCatalog views) {
        this.tools = List.of(factory.dataTool("run_sql", """
                One read-only SELECT in PostgreSQL syntax on the views %s. Give a column with percentages a name that contains pct."""
                .formatted(String.join(", ", new TreeSet<>(views.views().keySet()))), Input.class, (input, run) -> queries.run(input.sql(), run)));
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }

    @Override
    public boolean areFor(AccessScope scope, boolean sqlOn) {
        return sqlOn;
    }
}
