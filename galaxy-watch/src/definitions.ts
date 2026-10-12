export interface GalaxyWatchPlugin {
  echo(options: { value: string }): Promise<{ value: string }>;
}
