import data from '@/generated/release.json';

/** Written by the Pages workflow from the latest GitHub Release; null until one exists. */
export interface Release {
  tag: string;
  date: string;
  sizeBytes: number;
  sha256: string;
  label: string;
  assetName: string;
}

const REPO = 'https://github.com/g4stein/offline-upi-helper';

export const release = data as Release | null;
export const releasesPage = `${REPO}/releases`;
export const sourceCode = REPO;
export const downloadUrl = release ? `${REPO}/releases/download/${release.tag}/${release.assetName}` : releasesPage;
