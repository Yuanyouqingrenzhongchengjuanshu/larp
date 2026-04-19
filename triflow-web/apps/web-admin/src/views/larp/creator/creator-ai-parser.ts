export function cleanAiFieldValue(value: string) {
  return value
    .replace(/^["'{\s]+/, '')
    .replace(/[}"'\s]+$/, '')
    .trim();
}

export function extractAiField(suggestions: string[], labels: string | string[]) {
  const normalizedLabels = Array.isArray(labels) ? labels : [labels];

  for (const suggestion of suggestions) {
    for (const label of normalizedLabels) {
      if (!suggestion.includes(label)) {
        continue;
      }

      const separatorIndex = Math.max(suggestion.indexOf('：'), suggestion.indexOf(':'));
      const rawValue = separatorIndex >= 0
        ? suggestion.slice(separatorIndex + 1)
        : suggestion.slice(suggestion.indexOf(label) + label.length);
      const normalized = cleanAiFieldValue(rawValue);

      if (normalized) {
        return normalized;
      }
    }
  }

  return '';
}

export function parseAiLineList(value: string) {
  return value
    .split('\n')
    .map((item) => item.replace(/^[\s\-*•]+/, '').replace(/^"+|"+$/g, '').trim())
    .filter(Boolean);
}
