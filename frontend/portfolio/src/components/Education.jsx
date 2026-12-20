import React from 'react';
import { educationData } from '../data/education';
import { GraduationCap } from 'lucide-react';

export function Education() {
  return (
    <section id="education" className="py-24 px-6 max-w-4xl mx-auto text-white">
      <div className="text-center mb-16">
        <h2 className="text-xs font-mono text-cyan-400 tracking-widest uppercase mb-2">Academic</h2>
        <h3 className="text-3xl md:text-4xl font-bold tracking-tight">Education Timeline</h3>
      </div>

      <div className="space-y-8">
        {educationData.map((edu, idx) => (
          <div key={idx} className="relative pl-8 border-l border-cyan-500/30 ml-4">
            <div className="absolute -left-2 top-0 p-1.5 bg-black rounded-full border border-cyan-500/50 text-cyan-400">
              <GraduationCap className="w-4 h-4" />
            </div>
            <div className="bg-black/40 border border-white/10 p-6 rounded-xl">
              <span className="text-sm text-cyan-400 font-mono">{edu.duration}</span>
              <h4 className="text-lg font-bold mt-1 mb-2">{edu.title}</h4>
              <p className="text-gray-400">{edu.institution}</p>
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}
