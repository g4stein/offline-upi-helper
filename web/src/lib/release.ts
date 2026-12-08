import data from '@/generated/release.json';

/** Written by the Pages workflow from the newest GitHub Release; null until one exists. */
export interface Release {
  tag: string;
  date: string;
  sizeBytes: number;
  sha256: string;
  label: string;
  assetName: string;
}

export const release = data as Release | null;

/** The APK is copied into the site at deploy time, so it downloads from the same origin. */
export const downloadUrl = release ? `${import.meta.env.BASE_URL}download/${release.assetName}` : null;

/** Set by the Pages workflow only when the repository is public; otherwise no source link is shown. */
export const sourceCode: string | null = import.meta.env.VITE_SOURCE_URL || null;
