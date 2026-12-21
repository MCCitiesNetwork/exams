package com.minecraftcitiesnetwork.exams.paper.command;

/** Every permission node Exams checks. Each is declared in paper-plugin.yml; {@code PermissionsTest} checks both ways. */
public final class ExamsPermissions {

    public static final String ANSWER = "exams.command.answer";
    public static final String LIST = "exams.command.list";
    public static final String SHOW = "exams.command.show";
    public static final String CANCEL = "exams.command.cancel";
    public static final String HISTORY = "exams.command.history";
    public static final String HISTORY_OTHERS = "exams.command.history.others";
    public static final String CREATE = "exams.command.create";
    /** Also lets a player break an exam block. */
    public static final String DELTRIGGER = "exams.command.deltrigger";
    public static final String RELOAD = "exams.command.reload";

    private ExamsPermissions() {
    }
}
