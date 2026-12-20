import React from 'react';
import { Mail, Linkedin, Github } from 'lucide-react';
import { profileData } from '../data/profile';
import { socials } from '../data/socials';

export function Contact() {
  return (
    <section id="contact" className="py-24 px-6 max-w-4xl mx-auto text-center text-white">
      <h3 className="text-3xl font-bold mb-12">Connect With Me</h3>
      <div className="grid md:grid-cols-2 gap-6 max-w-lg mx-auto">
        <a href={`mailto:${profileData.primaryEmail}`} className="bg-white/5 border border-white/10 p-6 rounded-xl hover:bg-cyan-500/10 transition-colors">
          <Mail className="w-8 h-8 text-cyan-400 mx-auto mb-4" />
          <p className="font-semibold">{profileData.primaryEmail}</p>
        </a>
        <a href={socials.linkedin} target="_blank" rel="noopener noreferrer" className="bg-white/5 border border-white/10 p-6 rounded-xl hover:bg-cyan-500/10 transition-colors">
          <Linkedin className="w-8 h-8 text-cyan-400 mx-auto mb-4" />
          <p className="font-semibold">LinkedIn</p>
        </a>
      </div>
    </section>
  );
}
