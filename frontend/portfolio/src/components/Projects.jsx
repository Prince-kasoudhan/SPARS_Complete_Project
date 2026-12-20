import React, { useState } from 'react';
import { projectsData } from '../data/projects';
import { ExternalLink, Github, ArrowRight, Layers } from 'lucide-react';

export function Projects({ onSelectProject }) {
  return (
    <section id="projects" className="py-24 px-6 max-w-7xl mx-auto text-white">
      <div className="text-center mb-16">
        <h2 className="text-xs font-mono text-cyan-400 tracking-widest uppercase mb-2">Portfolio</h2>
        <h3 className="text-3xl md:text-4xl font-bold tracking-tight">Project Lab</h3>
      </div>

      <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-8">
        {projectsData.map((project) => (
          <div
            key={project.id}
            className="bg-black/40 border border-white/10 rounded-2xl p-6 flex flex-col justify-between hover:border-cyan-500/50 transition-all group"
          >
            <div>
              <div className="flex justify-between items-start mb-4">
                <span className="text-xs font-mono text-cyan-400 bg-cyan-950/50 px-3 py-1 rounded-full border border-cyan-500/30">
                  {project.category}
                </span>
                <span className="text-xs text-purple-400 bg-purple-950/50 px-2.5 py-1 rounded border border-purple-500/30">
                  {project.status}
                </span>
              </div>
              <h4 className="text-xl font-bold mb-3 group-hover:text-cyan-400 transition-colors">
                {project.title}
              </h4>
              <p className="text-gray-300 text-sm mb-6 leading-relaxed">
                {project.description}
              </p>
              <div className="flex flex-wrap gap-2 mb-6">
                {project.stack.map((tech, i) => (
                  <span key={i} className="text-xs bg-white/5 px-2.5 py-1 rounded text-gray-300 border border-white/10">
                    {tech}
                  </span>
                ))}
              </div>
            </div>

            <div className="flex items-center justify-between pt-4 border-t border-white/10">
              <button
                onClick={() => onSelectProject(project)}
                className="text-sm font-semibold text-cyan-400 flex items-center space-x-1 hover:underline"
              >
                <span>View Details</span>
                <ArrowRight className="w-4 h-4" />
              </button>
              {project.github && (
                <a
                  href={project.github}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="p-2 text-gray-400 hover:text-white transition-colors"
                >
                  <Github className="w-5 h-5" />
                </a>
              )}
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}
