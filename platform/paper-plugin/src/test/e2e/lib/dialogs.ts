import { poll, sleep } from '@plugwright/runner';
import type { Bot } from 'mineflayer';
import nbt from 'prismarine-nbt';
import type { Compound } from 'prismarine-nbt';

/** A dialog as a bot received it: what a player would read, and what each button sends. */
export interface Dialog {
    title: string;
    body: string[];
    buttons: DialogButton[];
    exit: DialogButton | null;
}

/** What a button sends when it is pressed, as the server wrote it. */
export interface ClickAction {
    /** The action's identifier, such as {@code minecraft:custom}. */
    id: string;
    /** The action's payload: the tags it carries. */
    additions: Compound['value'];
}

export interface DialogButton {
    label: string;
    tooltip: string;
    /** The click action as the server sent it, or null for a button that only closes. */
    action: ClickAction | null;
}

/**
 * The shapes below are what the protocol library hands over for a show_dialog packet: NBT that has
 * already been parsed into tags, nested by the server's own layout, and with no type of its own for
 * a dialog. Each is read as {@code unknown} and checked where it is used, never trusted as a type.
 */
type Loose = Record<string, unknown>;

function isLoose(value: unknown): value is Loose {
    return typeof value === 'object' && value !== null && !Array.isArray(value);
}

/** The value found by following {@code keys} down through nested objects, or undefined where the path ends. */
function dig(node: unknown, ...keys: string[]): unknown {
    return keys.reduce<unknown>((at, key) => (isLoose(at) ? at[key] : undefined), node);
}

function listOf(value: unknown): unknown[] {
    return Array.isArray(value) ? value : [];
}

/** The plain text of a text component as NBT: its own text and that of everything appended. */
function plain(node: unknown): string {
    if (node === null || node === undefined) return '';
    if (typeof node === 'string') return node;
    if (Array.isArray(node)) return node.map(plain).join('');
    if (!isLoose(node)) return '';
    if (node.type === 'string') return plain(node.value);
    if (node.type === 'list') return plain(dig(node, 'value', 'value'));
    if (node.type === 'compound') return plain(node.value);
    // A list of components holds compounds only, so a bare string among them is wrapped in a
    // compound under an empty key. Leaving that out drops every plain word between coloured ones.
    return plain(node['']) + plain(node.text) + plain(node.extra);
}

function actionOf(node: unknown): ClickAction | null {
    const id = dig(node, 'id', 'value');
    if (typeof id !== 'string') return null;
    const additions = dig(node, 'additions', 'value');
    return { id, additions: isLoose(additions) ? (additions as Compound['value']) : {} };
}

function button(node: unknown): DialogButton {
    const value = dig(node, 'value') ?? node;
    return {
        label: plain(dig(value, 'label')),
        tooltip: plain(dig(value, 'tooltip')),
        action: actionOf(dig(value, 'action', 'value')),
    };
}

/** Reads a show_dialog packet. */
function readDialog(packet: unknown): Dialog {
    const root = dig(packet, 'dialog', 'data', 'value') ?? dig(packet, 'dialog', 'value') ?? {};
    const body = dig(root, 'body');
    const bodyEntries = dig(body, 'value', 'value') ?? (body ? [dig(body, 'value')] : []);
    const actions = listOf(dig(root, 'actions', 'value', 'value')).map(button);
    // A screen with no buttons of its own is a notice: its one button is the way out.
    const notice = dig(root, 'action') ? button(dig(root, 'action')) : null;
    const exit = dig(root, 'exit_action');
    return {
        title: plain(dig(root, 'title')),
        body: listOf(bodyEntries).map(entry => plain(dig(entry, 'contents') ?? entry)),
        buttons: actions,
        exit: exit ? button(exit) : notice,
    };
}

/** The dialogs one bot has been shown that nobody has read yet, and who is waiting for the next. */
interface Inbox {
    queue: Dialog[];
    waiters: ((dialog: Dialog) => void)[];
}

/**
 * Kept from the moment a bot is first asked about, not from the moment somebody starts waiting:
 * dialogs can arrive a few milliseconds apart.
 */
const unread = new WeakMap<object, Inbox>();

function inbox(bot: Bot): Inbox {
    const known = unread.get(bot._client);
    if (known) return known;
    const created: Inbox = { queue: [], waiters: [] };
    bot._client.on('show_dialog', (packet: unknown) => {
        const dialog = readDialog(packet);
        const waiter = created.waiters.shift();
        if (waiter) waiter(dialog);
        else created.queue.push(dialog);
    });
    unread.set(bot._client, created);
    return created;
}

/** Forgets every dialog shown so far, so the next one read is the answer to what happens next. */
export function forgetDialogs(bot: Bot): void {
    inbox(bot).queue.length = 0;
}

/** Runs {@code act} and waits until the server closes this bot's dialog. Counts from before {@code act}. */
export async function closedAfter(bot: Bot, act: () => void | Promise<void>, timeoutMs = 5000): Promise<void> {
    let closed = false;
    const seen = (): void => { closed = true; };
    bot._client.once('clear_dialog', seen);
    try {
        await act();
        await poll(() => closed || undefined, { timeout: timeoutMs, message: `the server closed no dialog within ${timeoutMs}ms` });
    } finally {
        bot._client.removeListener('clear_dialog', seen);
    }
}

/** Waits for the next dialog the server shows this bot, or takes the first one nobody has read. */
export function nextDialog(bot: Bot, timeoutMs = 5000): Promise<Dialog> {
    const box = inbox(bot);
    const read = box.queue.shift();
    if (read) return Promise.resolve(read);
    return new Promise((resolve, reject) => {
        const waiter = (dialog: Dialog) => {
            clearTimeout(timer);
            resolve(dialog);
        };
        const timer = setTimeout(() => {
            box.waiters.splice(box.waiters.indexOf(waiter), 1);
            reject(new Error(`no dialog was shown within ${timeoutMs}ms`));
        }, timeoutMs);
        box.waiters.push(waiter);
    });
}

function varint(value: number): Buffer {
    const bytes: number[] = [];
    let rest = value >>> 0;
    do {
        let byte = rest & 0x7f;
        rest >>>= 7;
        if (rest !== 0) byte |= 0x80;
        bytes.push(byte);
    } while (rest !== 0);
    return Buffer.from(bytes);
}

/** An object or an array, either of which a path can step into. */
const isIndexable = (value: unknown): value is Record<string, unknown> => typeof value === 'object' && value !== null;

/**
 * A value inside the protocol data a bot speaks by, found by its path, or undefined when the path
 * leads nowhere. Mineflayer types none of it.
 */
function protocolAt(bot: Bot, ...path: (string | number)[]): unknown {
    const registry: unknown = bot.registry;
    return path.reduce<unknown>((at, step) => (isIndexable(at) ? at[String(step)] : undefined),
        isIndexable(registry) ? registry.protocol : undefined);
}

/**
 * The id of the packet a button press is sent as, for the version this bot speaks. Looked up by
 * name: it is 0x41 on 1.21.11 and 0x44 on 26.1, where three packets were added before it, and a
 * press sent under the wrong one is some other packet, which the server drops without a word.
 */
function clickPacketId(bot: Bot): number {
    // The bot's own data for the version it speaks, which is where Mineflayer gets its packets.
    const mappings = protocolAt(bot, 'play', 'toServer', 'types', 'packet', 1, 0, 'type', 1, 'mappings');
    const found = isIndexable(mappings) ? Object.entries(mappings).find(([, name]) => name === 'custom_click_action') : undefined;
    if (!found) throw new Error(`Minecraft ${bot.version} has no custom_click_action packet for a bot to press a button with`);
    return Number(found[0]);
}

/**
 * Sends a dialog click as the client does, whether or not the server offered it.
 *
 * The bytes are written here, and not through the client's own `write('custom_click_action', ...)`,
 * because the library has this packet's layout wrong, on 1.21.11 and on 26.1 alike. It describes
 * the payload as "a yes-or-no byte, then the NBT". The server reads "a length, then the NBT":
 * ServerboundCustomClickActionPacket decodes it with `optionalTagCodec` inside `lengthPrefixed`.
 * Sent the library's way, the server takes the yes byte for a length of one, reads one byte of
 * NBT, and drops the press without a word. Tried on a live server: no next screen. So: the
 * action's id, then its payload as nameless NBT behind a length.
 */
export function sendClick(bot: Bot, id: string, payload: Compound['value']): void {
    const named = nbt.writeUncompressed({ type: 'compound', name: '', value: payload }, 'big');
    // A named root is the tag id, a two-byte name length, then the body. On the wire it is nameless.
    const nameless = Buffer.concat([named.subarray(0, 1), named.subarray(3)]);
    const identifier = Buffer.from(id, 'utf8');
    bot._client.writeRaw(Buffer.concat([
        varint(clickPacketId(bot)), varint(identifier.length), identifier, varint(nameless.length), nameless,
    ]));
}

/** Longer than a server tick, with room for a slow one. */
const ONE_TICK_MS = 150;

/**
 * Presses a dialog button, as the client would, and resolves once the press is sent.
 *
 * It waits a tick first. The server makes a dialog's buttons clickable on the tick after it sends
 * the dialog; a bot answers within the same tick, which no person can, and a press that early is
 * dropped without a word.
 */
export async function press(bot: Bot, pressed: DialogButton): Promise<void> {
    if (!pressed.action) {
        throw new Error(`"${pressed.label}" has no click action to send`);
    }
    await sleep(ONE_TICK_MS);
    sendClick(bot, pressed.action.id, pressed.action.additions);
}

/**
 * Runs {@code act} and returns the dialog that follows it. The wait starts first, since the dialog
 * can arrive before {@code act} has finished. If {@code act} fails, the wait is left to run out
 * unobserved: its rejection is handled here so that it cannot end the process, and the failure of
 * {@code act} is what the caller sees.
 */
export async function dialogAfter(bot: Bot, act: () => void | Promise<void>, timeoutMs?: number): Promise<Dialog> {
    forgetDialogs(bot);
    const following = nextDialog(bot, timeoutMs);
    following.catch(() => undefined);
    await act();
    return following;
}

/** The dialog's button with this label. */
export function buttonOf(dialog: Dialog, label: string): DialogButton {
    const found = dialog.buttons.find(button => button.label === label);
    if (!found) throw new Error(`"${dialog.title}" has no button "${label}". It has: ${dialog.buttons.map(b => b.label).join(', ')}`);
    return found;
}
