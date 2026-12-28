package com.agenticreporter.agent;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Everything that the assistant must know about one kind of business. The core works with this interface only. The ready-made
 * reports come as {@link AgentTools}, the views as {@link com.agenticreporter.sql.ViewCatalog}.
 */
public interface BusinessPack {

    /** The beginning of the guide: whose data analyst the model is. */
    String role();

    /** The names of the ready-made reports that this user may use. */
    List<String> reportNames(boolean costs);

    /** The part of the guide about the views, the definitions and what is not in the data. Lines can carry conditions, see {@link Guide}. */
    String dataGuide();

    /** For lookup: "gross margin" and its definition. */
    Map<String, String> terms();

    /** For lookup: product, category, branch, employee. */
    List<String> nameKinds();

    /** What the system does not have, and the team that is responsible for it. */
    Map<String, String> missingDataTopics();

    /** The team that builds new ready-made reports. */
    String reportTeam();

    /** The title of a column in the language of the owner. */
    String columnTitle(String column, Locale locale);

    /** What the owner reads in a table instead of values such as IN_STORE. */
    Map<String, String> valueTitles(Locale locale);
}
