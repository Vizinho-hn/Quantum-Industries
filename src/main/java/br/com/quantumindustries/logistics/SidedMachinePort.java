package br.com.quantumindustries.logistics;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.transfer.*;
import net.neoforged.neoforge.transfer.energy.*;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Check the current mode on every operation, including calls through previously cached capabilities. */
public final class SidedMachinePort {
    private SidedMachinePort(){}
    public static EnergyHandler energy(BlockEntity machine,Direction face,EnergyHandler port) {
        if(face==null || !(machine instanceof MachineFaces.Owner))return port;
        return new DelegatingEnergyHandler(port){
            public int insert(int amount,TransactionContext tx){return MachineFaces.effective(machine,MachineFaces.Medium.ENERGY,face).allowsInput()?super.insert(amount,tx):0;}
            public int extract(int amount,TransactionContext tx){return MachineFaces.effective(machine,MachineFaces.Medium.ENERGY,face).allowsOutput()?super.extract(amount,tx):0;}
        };
    }
    public static ResourceHandler<ItemResource> items(BlockEntity machine,Direction face,ResourceHandler<ItemResource> port) {
        if(face==null)return port;
        return new DelegatingResourceHandler<>(port){
            private ConnectionMode mode(){return MachineFaces.effective(machine,MachineFaces.Medium.ITEMS,face);}
            public boolean isValid(int i,ItemResource item){return mode().allowsInput()&&super.isValid(i,item);}
            public int insert(int i,ItemResource item,int n,TransactionContext tx){return mode().allowsInput()?super.insert(i,item,n,tx):0;}
            public int insert(ItemResource item,int n,TransactionContext tx){return mode().allowsInput()?super.insert(item,n,tx):0;}
            public int extract(int i,ItemResource item,int n,TransactionContext tx){return mode().allowsOutput()?super.extract(i,item,n,tx):0;}
            public int extract(ItemResource item,int n,TransactionContext tx){return mode().allowsOutput()?super.extract(item,n,tx):0;}
        };
    }
}
