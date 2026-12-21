import type { ServerWrapper } from '@plugwright/runner';

interface RestartableEnvironment {
    restart?(whileStopped?: () => Promise<void>): Promise<void>;
}

/**
 * Restarts the server with the bots still connected, as a real /stop finds its players: the
 * server disables its plugins first and only then disconnects them. server.restart() disconnects
 * every bot before it stops the server, which a plugin sees as players leaving, not a stop.
 * Each bot is then gone; player.rejoin() makes a new one.
 */
export async function restartWithPlayersOnline(server: ServerWrapper, env: unknown,
                                               whileStopped?: () => Promise<void>): Promise<void> {
    const restartable = env as RestartableEnvironment;
    if (!restartable.restart) throw new Error('this environment cannot restart its server');
    await restartable.restart(whileStopped);
    server.session.refreshConsole();
}
