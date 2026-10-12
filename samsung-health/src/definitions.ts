export interface SamsungHealthPlugin {
  echo(options: { value: string }): Promise<{ value: string }>;
}
