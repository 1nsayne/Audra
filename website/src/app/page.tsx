import React from "react";
import { getLatestAudraRelease } from "@/lib/releases";
import { Navbar } from "@/components/Navbar";
import { HeroSection } from "@/components/HeroSection";
import { VisualizerStudio } from "@/components/VisualizerStudio";
import { FeaturesBento } from "@/components/FeaturesBento";
import { ScreenshotGallery } from "@/components/ScreenshotGallery";
import { DownloadSection } from "@/components/DownloadSection";
import { ChangelogPreview } from "@/components/ChangelogPreview";
import { FaqAndCreator } from "@/components/FaqAndCreator";
import { Footer } from "@/components/Footer";

export const revalidate = 300;

export default async function HomePage() {
  const release = await getLatestAudraRelease();

  return (
    <div className="flex min-h-screen flex-col">
      <Navbar release={release} />
      <main className="flex-1">
        <HeroSection release={release} />
        <VisualizerStudio />
        <FeaturesBento />
        <ScreenshotGallery />
        <DownloadSection release={release} />
        <ChangelogPreview />
        <FaqAndCreator />
      </main>
      <Footer />
    </div>
  );
}
