export interface PoliBandPlugin {
  echo(options: { value: string }): Promise<{ value: string }>;
}
