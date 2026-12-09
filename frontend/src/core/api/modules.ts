export type ModuleDescriptor = {
  id: string;
  name: string;
  description: string;
  availability: 'AVAILABLE' | 'PLANNED';
};

export async function getModules(signal: AbortSignal): Promise<ModuleDescriptor[]> {
  const response = await fetch('/api/v1/modules', { signal, headers: { Accept: 'application/json' } });
  if (!response.ok) throw new Error('Module registry unavailable');
  const data: unknown = await response.json();
  if (!Array.isArray(data) || !data.every(m => m && typeof m.id === 'string' &&
    typeof m.name === 'string' && typeof m.description === 'string' &&
    ['AVAILABLE', 'PLANNED'].includes(m.availability))) {
    throw new Error('Invalid module registry response');
  }
  return data as ModuleDescriptor[];
}
