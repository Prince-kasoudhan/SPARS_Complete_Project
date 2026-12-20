import React, { useState, useRef, useEffect } from 'react';
import { Terminal as TerminalIcon, Send } from 'lucide-react';

export function Terminal() {
  const [output, setOutput] = useState([
    { type: 'text', content: 'PRINCE.OS v1.0.0 | Type "help" for commands.' }
  ]);
  const [input, setInput] = useState('');
  const endRef = useRef(null);

  useEffect(() => endRef.current?.scrollIntoView({ behavior: 'smooth' }), [output]);

  const handleCommand = (cmd) => {
    const command = cmd.toLowerCase().trim();
    let response = '';

    switch (command) {
      case 'help': response = 'Available: help, about, skills, projects, education, contact, clear'; break;
      case 'about': response = 'Java Full Stack Dev | GenAI | Cybersecurity.'; break;
      case 'skills': response = 'Programming, Frontend, Backend, Database, AI, Cybersecurity, Tools.'; break;
      case 'projects': response = 'SPARS, Tic Tac Toe, File Converter.'; break;
      case 'education': response = 'B.Tech CSE @ GLBITM, Diploma in CSE.'; break;
      case 'contact': response = 'princekasoudhan88@gmail.com'; break;
      case 'clear': setOutput([]); return;
      default: response = `Unknown command: ${command}`;
    }

    setOutput((prev) => [...prev, { type: 'cmd', content: cmd }, { type: 'text', content: response }]);
  };

  return (
    <section id="terminal" className="py-24 px-6 max-w-4xl mx-auto">
      <div className="bg-black border border-cyan-500/30 rounded-xl p-6 font-mono text-sm shadow-[0_0_30px_rgba(6,182,212,0.15)]">
        <div className="flex items-center space-x-2 mb-4 text-cyan-400">
          <TerminalIcon className="w-5 h-5" />
          <span className="font-bold">PRINCE.OS TERMINAL</span>
        </div>
        <div className="space-y-2 h-64 overflow-y-auto mb-4 text-gray-300">
          {output.map((line, i) => (
            <div key={i} className={line.type === 'cmd' ? 'text-cyan-400' : ''}>
              {line.type === 'cmd' && '> '}
              {line.content}
            </div>
          ))}
          <div ref={endRef} />
        </div>
        <form onSubmit={(e) => { e.preventDefault(); handleCommand(input); setInput(''); }} className="flex">
          <span className="text-cyan-400 mr-2">{'>'}</span>
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            className="flex-1 bg-transparent outline-none text-white"
            autoFocus
          />
        </form>
      </div>
    </section>
  );
}
