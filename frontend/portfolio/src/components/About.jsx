import React from 'react';
import { profileData } from '../data/profile';
import { GraduationCap, Award, BookOpen } from 'lucide-react';

export function About() {
  return (
    <section className="py-24 px-6 max-w-7xl mx-auto text-white">
      <div className="text-center mb-16">
        <h2 className="text-xs font-mono text-cyan-400 tracking-widest uppercase mb-2">Background</h2>
        <h3 className="text-3xl md:text-4xl font-bold tracking-tight">About My Journey</h3>
      </div>

      <div className="grid md:grid-cols-2 gap-12 items-center">
        <div className="space-y-6">
          <p className="text-gray-300 leading-relaxed text-lg">{profileData.bio}</p>
          <div className="flex items-center space-x-4">
            <div className="p-3 bg-cyan-500/10 border border-cyan-500/20 rounded-xl text-cyan-400">
              <GraduationCap className="w-6 h-6" />
            </div>
            <div>
              <h4 className="font-semibold text-white">{profileData.degree}</h4>
              <p className="text-sm text-gray-400">{profileData.college}</p>
            </div>
          </div>
          <div className="flex items-center space-x-4">
            <div className="p-3 bg-purple-500/10 border border-purple-500/20 rounded-xl text-purple-400">
              <BookOpen className="w-6 h-6" />
            </div>
            <div>
              <h4 className="font-semibold text-white">Previous Education</h4>
              <p className="text-sm text-gray-400">{profileData.previousEducation}</p>
            </div>
          </div>
        </div>

        <div className="bg-black/40 border border-white/10 p-8 rounded-2xl backdrop-blur-md">
          <h4 className="text-lg font-bold mb-4 text-cyan-400">Professional Focus</h4>
          <ul className="space-y-3 text-sm text-gray-300">
            <li className="flex items-center space-x-3">
              <span className="w-2 h-2 rounded-full bg-cyan-400"></span>
              <span>Java Full Stack Architecture & REST APIs</span>
            </li>
            <li className="flex items-center space-x-3">
              <span className="w-2 h-2 rounded-full bg-purple-400"></span>
              <span>Generative AI & Gemini API Integration</span>
            </li>
            <li className="flex items-center space-x-3">
              <span className="w-2 h-2 rounded-full bg-cyan-400"></span>
              <span>Cybersecurity Fundamentals & Network Concepts</span>
            </li>
          </ul>
        </div>
      </div>
    </section>
  );
}
