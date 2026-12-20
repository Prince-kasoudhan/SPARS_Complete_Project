import React from 'react';
import { X, Github, ExternalLink, CheckCircle2 } from 'lucide-react';

export function ProjectModal({ project, onClose }) {
  if (!project) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/80 backdrop-blur-md flex items-center justify-center p-4">
      <div className="bg-black border border-cyan-500/30 rounded-2xl max-w-2xl w-full p-8 text-white relative shadow-[0_0_50px_rgba(6,182,212,0.2)]">
        <button
          onClick={onClose}
          className="absolute top-6 right-6 text-gray-400 hover:text-white p-2 rounded-lg bg-white/5 border border-white/10"
        >
          <X className="w-5 h-5" />
        </button>

        <span className="text-xs font-mono text-cyan-400 bg-cyan-950/50 px-3 py-1 rounded-full border border-cyan-500/30">
          {project.category}
        </span>
        <h3 className="text-2xl font-bold mt-4 mb-2">{project.title}</h3>
        <p className="text-gray-300 text-sm mb-6">{project.description}</p>

        <div className="mb-6">
          <h4 className="text-sm font-semibold text-cyan-400 uppercase tracking-wider mb-3">Key Features</h4>
          <ul className="space-y-2">
            {project.features.map((feature, i) => (
              <li key={i} className="flex items-center space-x-3 text-sm text-gray-300">
                <CheckCircle2 className="w-4 h-4 text-cyan-400 flex-shrink-0" />
                <span>{feature}</span>
              </li>
            ))}
          </ul>
        </div>

        <div className="mb-8">
          <h4 className="text-sm font-semibold text-cyan-400 uppercase tracking-wider mb-3">Technology Stack</h4>
          <div className="flex flex-wrap gap-2">
            {project.stack.map((tech, i) => (
              <span key={i} className="text-xs bg-white/5 px-3 py-1.5 rounded-lg text-gray-200 border border-white/10">
                {tech}
              </span>
            ))}
          </div>
        </div>

        <div className="flex gap-4">
          {project.github && (
            <a
              href={project.github}
              target="_blank"
              rel="noopener noreferrer"
              className="flex-1 py-3 px-4 bg-white/10 hover:bg-white/20 border border-white/20 rounded-xl font-semibold flex items-center justify-center space-x-2 transition-colors"
            >
              <Github className="w-5 h-5" />
              <span>GitHub Repository</span>
            </a>
          )}
        </div>
      </div>
    </div>
  );
}
