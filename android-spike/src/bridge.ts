import { registerPlugin, type PluginListenerHandle } from '@capacitor/core';

// Narrow bridge to the ONE native Room database. The web layer holds no authoritative task copy:
// it asks native for a snapshot after every action and whenever native reports a change
// (including changes made by home-screen widgets while the app is open).

export type ListName = 'BACKLOG' | 'TODAY' | 'PRIORITY';

export interface TaskDto {
  id: string;
  title: string;
  list: ListName;
  status: 'ACTIVE' | 'COMPLETED';
  position: number;
  version: number;
  completedAt: number | null;
}

export interface UndoDto {
  taskId: string;
  /** Epoch ms after which Undo is refused by native code. Stored in Room, not an in-memory timer. */
  deadlineMs: number;
  resultingVersion: number;
}

export interface DiagDto {
  ts: number;
  kind: string;
  detail: string;
}

export interface Snapshot {
  tasks: TaskDto[];
  undo: UndoDto[];
  outboxCount: number;
  nowMs: number;
  /** Newest-first native event log (COMPLETE / UNDO / RENDER / EXPIRY_REDRAW), for timing evidence. */
  diag: DiagDto[];
}

export interface UndoResult {
  ok: boolean;
  /** RESTORED_ORIGINAL | RESTORED_TO_BACKLOG_PRIORITY_FULL | or a refusal code */
  outcome: string;
}

export interface LaunchRoute {
  route: 'none' | 'details' | 'capture' | 'list';
  taskId?: string;
  list?: ListName;
}

interface FamilyTodoBridgePlugin {
  snapshot(): Promise<Snapshot>;
  addTask(opts: { title: string }): Promise<{ id: string }>;
  completeTask(opts: { id: string }): Promise<{ ok: boolean; outcome: string }>;
  undoComplete(opts: { id: string; resultingVersion: number }): Promise<UndoResult>;
  moveTask(opts: { id: string; list: ListName }): Promise<{ ok: boolean; outcome: string }>;
  seedSynthetic(): Promise<{ seeded: boolean }>;
  resetAll(): Promise<void>;
  getLaunchRoute(): Promise<LaunchRoute>;
  addListener(event: 'changed', fn: () => void): Promise<PluginListenerHandle>;
  addListener(event: 'route', fn: (r: LaunchRoute) => void): Promise<PluginListenerHandle>;
}

export const Bridge = registerPlugin<FamilyTodoBridgePlugin>('FamilyTodoBridge');
