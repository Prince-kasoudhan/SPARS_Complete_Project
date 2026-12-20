import React, { useState } from 'react';
import { Loader } from './components/Loader';
import { Navbar } from './components/Navbar';
import { Hero } from './components/Hero';
import { About } from './components/About';
import { Skills } from './components/Skills';
import { Projects } from './components/Projects';
import { ProjectModal } from './components/ProjectModal';
import { Education } from './components/Education';
import { Terminal } from './components/Terminal';
import { GenAI } from './components/GenAI';
import { Contact } from './components/Contact';
import { Footer } from './components/Footer';

export default function App() {
  const [loading, setLoading] = useState(true);
  const [selectedProject, setSelectedProject] = useState(null);

  return (
    <div className="bg-black min-h-screen text-white font-sans selection:bg-cyan-500 selection:text-black">
      {loading && <Loader onComplete={() => setLoading(false)} />}
      <Navbar />
      <Hero />
      <About />
      <Skills />
      <Projects onSelectProject={(project) => setSelectedProject(project)} />
      <Education />
      <Terminal />
      <GenAI />
      <Contact />
      <Footer />

      <ProjectModal project={selectedProject} onClose={() => setSelectedProject(null)} />
    </div>
  );
}
