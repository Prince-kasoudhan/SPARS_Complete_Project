import React from 'react';
import { skillsData } from '../data/skills';
import { Cpu, CheckCircle2, Clock } from 'lucide-react';

export function Skills() {
  return (
    <section id="skills" className="py-24 px-6 max-w-7xl mx-auto text-white">
      <div className="text-center mb-16">
        <h2 className="text-xs font-mono text-cyan-400 tracking-widest uppercase mb-2">Constellation</h2>
        <h3 className="text-3xl md:text-4xl font-bold tracking-tight">Skills & Tech Stack</h3>
      </div>

      <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-6">
        {skillsData.map((group, idx) => (
          <div key={idx} className="bg-black/40 border border-white/10 p-6 rounded-xl hover:border-cyan-500/50 transition-all">
            <div className="flex items-center justify-between mb-4">
              <h4 className="font-bold text-lg text-cyan-400">{group.category}</h4>
              {group.status && (
                <span className="text-xs px-2 py-1 rounded bg-purple-500/20 text-purple-300 border border-purple-500/30">
                  {group.status}
                </span>
              )}
            </div>
            <div className="flex flex-wrap gap-2">
              {group.skills.map((skill, sIdx) => (
                <span
                  key={sIdx}
                  className="px-3 py-1.5 bg-white/5 border border-white/10 rounded-lg text-sm text-gray-200"
                >
                  {skill}
                </span>
              ))}
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}
